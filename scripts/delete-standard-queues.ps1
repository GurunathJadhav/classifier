$env:AWS_PAGER = ""
$ErrorActionPreference = "Continue"

# Load .env
$envFile = Join-Path $PSScriptRoot "..\\.env"
Get-Content $envFile | Where-Object { $_ -match "^[^#].+=." } | ForEach-Object {
    $parts = $_ -split "=", 2
    [System.Environment]::SetEnvironmentVariable($parts[0].Trim(), $parts[1].Trim(), "Process")
}

$account = "998274971640"
$region  = "us-east-1"

# These Standard queues are replaced by FIFO equivalents - safe to delete
$toDelete = @(
    "document-ai-queue",
    "document-classification-queue",
    "document-exception-queue",
    "document-human-queue",
    "document-classifier-textract-dlq",
    "document-classifier-upload-dlq"
)

Write-Host ""
Write-Host "=== Deleting old Standard Queues ===" -ForegroundColor Cyan
foreach ($q in $toDelete) {
    $url = "https://sqs.$region.amazonaws.com/$account/$q"
    Write-Host "  Deleting $q ..." -NoNewline
    aws sqs delete-queue --queue-url $url --region $region 2>&1 | Out-Null
    if ($LASTEXITCODE -eq 0) {
        Write-Host " DELETED" -ForegroundColor Green
    } else {
        Write-Host " NOT FOUND / ALREADY GONE" -ForegroundColor Yellow
    }
    # SQS requires 60s before same-name can be recreated - just deleting here
}

Write-Host ""
Write-Host "=== Queues Kept (Standard - required) ===" -ForegroundColor Cyan
Write-Host "  document-intake-queue   (S3 event source - MUST be Standard)"
Write-Host "  document-pipeline-dlq   (DLQ for intake queue)"
Write-Host ""
Write-Host "=== Current FIFO Queues ===" -ForegroundColor Cyan
Write-Host "  document-pipeline-fifo-dlq.fifo"
Write-Host "  document-classification-queue.fifo"
Write-Host "  document-ai-queue.fifo"
Write-Host "  document-human-queue.fifo"
Write-Host "  document-exception-queue.fifo"
Write-Host ""
Write-Host "Done." -ForegroundColor Green
