param(
    [string]$Region                  = "us-east-1",
    [string]$BucketName              = "document-intake-classifier",
    [string]$DlqName                 = "document-pipeline-dlq",
    [string]$IntakeQueueName         = "document-intake-queue",
    [string]$FifoDlqName             = "document-pipeline-fifo-dlq.fifo",
    [string]$ClassificationQueueName = "document-classification-queue.fifo",
    [string]$AiQueueName             = "document-ai-queue.fifo",
    [string]$HumanQueueName          = "document-human-queue.fifo",
    [string]$ExceptionQueueName      = "document-exception-queue.fifo"
)

$ErrorActionPreference = "Stop"

# Load credentials from .env file in project root
$envFile = Join-Path $PSScriptRoot "..\\.env"
if (Test-Path $envFile) {
    Get-Content $envFile | Where-Object { $_ -match "^\s*([^#][^=]+)=(.*)$" } | ForEach-Object {
        $parts = $_ -split "=", 2
        $key   = $parts[0].Trim()
        $value = $parts[1].Trim()
        [System.Environment]::SetEnvironmentVariable($key, $value, "Process")
    }
    Write-Host "Loaded credentials from .env" -ForegroundColor DarkGray
}

function Invoke-AwsJson {
    param([string[]]$Arguments)
    $output = aws @Arguments --output json 2>&1
    if ($LASTEXITCODE -ne 0) { throw "AWS CLI error: $output" }
    return $output | ConvertFrom-Json
}

function Write-JsonFile {
    param([string]$Path, [object]$Value)
    $Value | ConvertTo-Json -Depth 20 -Compress | Set-Content -Path $Path -Encoding ascii
}

function Get-QueueArn {
    param([string]$QueueUrl)
    $result = Invoke-AwsJson -Arguments @(
        "sqs", "get-queue-attributes",
        "--queue-url", $QueueUrl,
        "--attribute-names", "QueueArn",
        "--region", $Region
    )
    return $result.Attributes.QueueArn
}

function Ensure-StandardQueue {
    param([string]$QueueName, [hashtable]$ExtraAttributes = @{})
    $attributes = @{ ReceiveMessageWaitTimeSeconds = "20" } + $ExtraAttributes
    $attrFile = Join-Path $env:TEMP "$QueueName-attrs.json"
    Write-JsonFile -Path $attrFile -Value $attributes
    $result = Invoke-AwsJson -Arguments @(
        "sqs", "create-queue",
        "--queue-name", $QueueName,
        "--attributes", "file://$attrFile",
        "--region", $Region
    )
    $arn = Get-QueueArn -QueueUrl $result.QueueUrl
    Write-Host "  [Standard] $QueueName"
    Write-Host "             URL: $($result.QueueUrl)"
    Write-Host "             ARN: $arn"
    return [pscustomobject]@{ Name = $QueueName; Url = $result.QueueUrl; Arn = $arn }
}

function Ensure-FifoQueue {
    param([string]$QueueName, [hashtable]$ExtraAttributes = @{})
    if (-not $QueueName.EndsWith(".fifo")) { throw "FIFO queue name must end with .fifo: $QueueName" }
    $attributes = @{
        FifoQueue                     = "true"
        ContentBasedDeduplication    = "true"
        ReceiveMessageWaitTimeSeconds = "20"
    } + $ExtraAttributes
    $attrFile = Join-Path $env:TEMP "$QueueName-attrs.json"
    Write-JsonFile -Path $attrFile -Value $attributes
    $result = Invoke-AwsJson -Arguments @(
        "sqs", "create-queue",
        "--queue-name", $QueueName,
        "--attributes", "file://$attrFile",
        "--region", $Region
    )
    $arn = Get-QueueArn -QueueUrl $result.QueueUrl
    Write-Host "  [FIFO] $QueueName"
    Write-Host "         URL: $($result.QueueUrl)"
    Write-Host "         ARN: $arn"
    return [pscustomobject]@{ Name = $QueueName; Url = $result.QueueUrl; Arn = $arn }
}

Write-Host ""
Write-Host "=== Document Classifier SQS Setup ===" -ForegroundColor Cyan
Write-Host "Region : $Region"
Write-Host "Bucket : $BucketName"

$identity  = Invoke-AwsJson -Arguments @("sts", "get-caller-identity", "--region", $Region)
$accountId = $identity.Account
$bucketArn = "arn:aws:s3:::$BucketName"
Write-Host "Account: $accountId"

# 1. Standard DLQ (intake queue DLQ - must be Standard to match intake queue)
Write-Host ""
Write-Host "--- [1/6] Standard DLQ ---" -ForegroundColor Yellow
$dlq = Ensure-StandardQueue -QueueName $DlqName

# 2. Standard Intake Queue (S3 event notifications CANNOT send to FIFO queues)
Write-Host ""
Write-Host "--- [2/6] Standard Intake Queue (S3 source - must be Standard) ---" -ForegroundColor Yellow
$standardRedrive = @{
    RedrivePolicy = (@{ deadLetterTargetArn = $dlq.Arn; maxReceiveCount = "5" } | ConvertTo-Json -Compress)
}
$intakeQueue = Ensure-StandardQueue -QueueName $IntakeQueueName -ExtraAttributes $standardRedrive

# 3. FIFO DLQ (shared DLQ for all internal FIFO queues)
Write-Host ""
Write-Host "--- [3/6] FIFO DLQ (shared by internal pipeline queues) ---" -ForegroundColor Yellow
$fifoDlq = Ensure-FifoQueue -QueueName $FifoDlqName

# 4. Internal FIFO Queues
Write-Host ""
Write-Host "--- [4/6] Internal FIFO Queues ---" -ForegroundColor Yellow
$fifoRedrive = @{
    RedrivePolicy = (@{ deadLetterTargetArn = $fifoDlq.Arn; maxReceiveCount = "5" } | ConvertTo-Json -Compress)
}
$classificationQueue = Ensure-FifoQueue -QueueName $ClassificationQueueName -ExtraAttributes $fifoRedrive
$aiQueue             = Ensure-FifoQueue -QueueName $AiQueueName             -ExtraAttributes $fifoRedrive
$humanQueue          = Ensure-FifoQueue -QueueName $HumanQueueName          -ExtraAttributes $fifoRedrive
$exceptionQueue      = Ensure-FifoQueue -QueueName $ExceptionQueueName      -ExtraAttributes $fifoRedrive

# 5. Attach S3 send-message policy to intake queue
Write-Host ""
Write-Host "--- [5/6] Attaching S3 to SQS Policy on Intake Queue ---" -ForegroundColor Yellow

$intakePolicy = @{
    Version   = "2012-10-17"
    Statement = @(
        @{
            Sid       = "AllowS3IncomingZipEvents"
            Effect    = "Allow"
            Principal = @{ Service = "s3.amazonaws.com" }
            Action    = "sqs:SendMessage"
            Resource  = $intakeQueue.Arn
            Condition = @{
                ArnEquals    = @{ "aws:SourceArn"     = $bucketArn }
                StringEquals = @{ "aws:SourceAccount" = $accountId }
            }
        }
    )
}

$policyFile     = Join-Path $env:TEMP "intake-policy.json"
$policyAttrFile = Join-Path $env:TEMP "intake-policy-attr.json"
Write-JsonFile -Path $policyFile -Value $intakePolicy
Write-JsonFile -Path $policyAttrFile -Value @{ Policy = (Get-Content $policyFile -Raw) }

aws sqs set-queue-attributes `
    --queue-url $intakeQueue.Url `
    --attributes "file://$policyAttrFile" `
    --region $Region | Out-Null
Write-Host "  Policy applied."

# 6. Configure S3 bucket notification
Write-Host ""
Write-Host "--- [6/6] Configuring S3 Bucket Notification ---" -ForegroundColor Yellow

$notificationConfig = @{
    QueueConfigurations = @(
        @{
            Id       = "document-intake-incoming-zip"
            QueueArn = $intakeQueue.Arn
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
}

$notificationFile = Join-Path $env:TEMP "s3-notification.json"
Write-JsonFile -Path $notificationFile -Value $notificationConfig

aws s3api put-bucket-notification-configuration `
    --bucket $BucketName `
    --notification-configuration "file://$notificationFile" `
    --region $Region | Out-Null
Write-Host "  S3 notification configured."

# Summary
Write-Host ""
Write-Host "=== Queue URLs for .env ===" -ForegroundColor Green
Write-Host "AWS_SQS_DOCUMENT_INTAKE_QUEUE_URL=$($intakeQueue.Url)"
Write-Host "AWS_SQS_DOCUMENT_CLASSIFICATION_QUEUE_URL=$($classificationQueue.Url)"
Write-Host "AWS_SQS_AI_QUEUE_URL=$($aiQueue.Url)"
Write-Host "AWS_SQS_HUMAN_QUEUE_URL=$($humanQueue.Url)"
Write-Host "AWS_SQS_EXCEPTION_QUEUE_URL=$($exceptionQueue.Url)"
Write-Host ""
Write-Host "Setup complete." -ForegroundColor Green
