$ErrorActionPreference = "Continue"
$env:AWS_PAGER = ""

# Load .env
$envFile = Join-Path $PSScriptRoot "..\\.env"
Get-Content $envFile | Where-Object { $_ -match "^[^#].+=.+" } | ForEach-Object {
    $parts = $_ -split "=", 2
    [System.Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), "Process")
}

$Region    = "us-east-1"
$AccountId = "998274971640"
$Bucket    = "document-intake-classifier"
$BucketArn = "arn:aws:s3:::$Bucket"

$IntakeQueueUrl = "https://sqs.us-east-1.amazonaws.com/$AccountId/document-intake-queue"
$IntakeQueueArn = "arn:aws:sqs:$Region`:$AccountId`:document-intake-queue"

$ClassificationQueueUrl = "https://sqs.us-east-1.amazonaws.com/$AccountId/document-classification-queue.fifo"
$AiQueueUrl             = "https://sqs.us-east-1.amazonaws.com/$AccountId/document-ai-queue.fifo"
$HumanQueueUrl          = "https://sqs.us-east-1.amazonaws.com/$AccountId/document-human-queue.fifo"
$ExceptionQueueUrl      = "https://sqs.us-east-1.amazonaws.com/$AccountId/document-exception-queue.fifo"

# -----------------------------------------------------------------------
# 1. Verify S3 bucket
# -----------------------------------------------------------------------
Write-Host ""
Write-Host "=== [CHECK] S3 Bucket ===" -ForegroundColor Cyan
$bucketCheck = aws s3api head-bucket --bucket $Bucket --region $Region 2>&1
if ($LASTEXITCODE -eq 0) {
    Write-Host "  Bucket '$Bucket' exists and is accessible." -ForegroundColor Green
} else {
    Write-Host "  Bucket check output: $bucketCheck" -ForegroundColor Red
    Write-Host "  WARNING: Bucket not accessible. S3 notification step will be skipped." -ForegroundColor Yellow
}

# -----------------------------------------------------------------------
# 2. Verify all queues exist
# -----------------------------------------------------------------------
Write-Host ""
Write-Host "=== [CHECK] All SQS Queues ===" -ForegroundColor Cyan
$queues = @(
    "document-pipeline-dlq",
    "document-pipeline-fifo-dlq.fifo",
    "document-intake-queue",
    "document-classification-queue.fifo",
    "document-ai-queue.fifo",
    "document-human-queue.fifo",
    "document-exception-queue.fifo"
)
foreach ($q in $queues) {
    $url    = "https://sqs.$Region.amazonaws.com/$AccountId/$q"
    $result = aws sqs get-queue-attributes --queue-url $url --attribute-names FifoQueue --region $Region --output json 2>&1
    $ok     = ($LASTEXITCODE -eq 0)
    if ($ok) {
        $attrs = ($result -join "") | ConvertFrom-Json
        $type  = if ($attrs.Attributes.FifoQueue -eq "true") { "FIFO    " } else { "Standard" }
        Write-Host "  [OK $type] $q" -ForegroundColor Green
    } else {
        $errText = ($result -join " ")
        Write-Host "  [MISSING ] $q" -ForegroundColor Red
        Write-Host "              $errText" -ForegroundColor DarkRed
    }
}

# -----------------------------------------------------------------------
# 3. Attach S3 -> SQS send-message policy to intake queue
# -----------------------------------------------------------------------
Write-Host ""
Write-Host "=== [STEP 5] Attaching S3 Policy to Intake Queue ===" -ForegroundColor Cyan

$policy = @{
    Version   = "2012-10-17"
    Statement = @(
        @{
            Sid       = "AllowS3IncomingZipEvents"
            Effect    = "Allow"
            Principal = @{ Service = "s3.amazonaws.com" }
            Action    = "sqs:SendMessage"
            Resource  = $IntakeQueueArn
            Condition = @{
                ArnEquals    = @{ "aws:SourceArn"     = $BucketArn }
                StringEquals = @{ "aws:SourceAccount" = $AccountId }
            }
        }
    )
} | ConvertTo-Json -Depth 20 -Compress

$policyAttr = @{ Policy = $policy } | ConvertTo-Json -Depth 5 -Compress

$policyFile = Join-Path $env:TEMP "intake-queue-policy-attr.json"
$policyAttr | Set-Content -Path $policyFile -Encoding ascii

$policyResult = aws sqs set-queue-attributes `
    --queue-url $IntakeQueueUrl `
    --attributes "file://$policyFile" `
    --region $Region 2>&1

if ($LASTEXITCODE -eq 0) {
    Write-Host "  Policy applied successfully." -ForegroundColor Green
} else {
    Write-Host "  Policy error: $policyResult" -ForegroundColor Red
}

# -----------------------------------------------------------------------
# 4. Configure S3 bucket notification -> intake queue
# -----------------------------------------------------------------------
Write-Host ""
Write-Host "=== [STEP 6] Configuring S3 Bucket Notification ===" -ForegroundColor Cyan

$notification = @{
    QueueConfigurations = @(
        @{
            Id       = "document-intake-incoming-zip"
            QueueArn = $IntakeQueueArn
            Events   = @("s3:ObjectCreated:*")
            Filter   = @{
                Key = @{
                    FilterRules = @(
                        @{ Name = "prefix"; Value = "incoming/" }
                        @{ Name = "suffix"; Value = ".zip" }
                    )
                }
            }
        }
    )
} | ConvertTo-Json -Depth 20 -Compress

$notifFile = Join-Path $env:TEMP "s3-notification.json"
$notification | Set-Content -Path $notifFile -Encoding ascii

$notifResult = aws s3api put-bucket-notification-configuration `
    --bucket $Bucket `
    --notification-configuration "file://$notifFile" `
    --region $Region 2>&1

if ($LASTEXITCODE -eq 0) {
    Write-Host "  S3 notification configured successfully." -ForegroundColor Green
} else {
    Write-Host "  Notification error: $notifResult" -ForegroundColor Red
}

# -----------------------------------------------------------------------
# 5. Update .env with queue URLs
# -----------------------------------------------------------------------
Write-Host ""
Write-Host "=== [STEP 7] Updating .env with Queue URLs ===" -ForegroundColor Cyan

$envContent = Get-Content $envFile -Raw

$replacements = @{
    "AWS_SQS_DOCUMENT_INTAKE_QUEUE_URL="          = "AWS_SQS_DOCUMENT_INTAKE_QUEUE_URL=$IntakeQueueUrl"
    "AWS_SQS_DOCUMENT_CLASSIFICATION_QUEUE_URL="  = "AWS_SQS_DOCUMENT_CLASSIFICATION_QUEUE_URL=$ClassificationQueueUrl"
    "AWS_SQS_AI_QUEUE_URL="                       = "AWS_SQS_AI_QUEUE_URL=$AiQueueUrl"
    "AWS_SQS_HUMAN_QUEUE_URL="                    = "AWS_SQS_HUMAN_QUEUE_URL=$HumanQueueUrl"
    "AWS_SQS_EXCEPTION_QUEUE_URL="                = "AWS_SQS_EXCEPTION_QUEUE_URL=$ExceptionQueueUrl"
}

foreach ($key in $replacements.Keys) {
    $escapedKey = [regex]::Escape($key)
    $envContent = $envContent -replace "(?m)^$escapedKey.*$", $replacements[$key]
}

$envContent | Set-Content -Path $envFile -Encoding ascii -NoNewline
Write-Host "  .env updated." -ForegroundColor Green

# -----------------------------------------------------------------------
# Summary
# -----------------------------------------------------------------------
Write-Host ""
Write-Host "=== Queue URLs Written to .env ===" -ForegroundColor Green
Write-Host "  INTAKE        : $IntakeQueueUrl"
Write-Host "  CLASSIFICATION: $ClassificationQueueUrl"
Write-Host "  AI            : $AiQueueUrl"
Write-Host "  HUMAN         : $HumanQueueUrl"
Write-Host "  EXCEPTION     : $ExceptionQueueUrl"
Write-Host ""
Write-Host "Done." -ForegroundColor Green
