$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot

# Keeps database/attachment volumes; use `docker compose down -v` to delete data.
docker compose down
Write-Host "服务已停止（数据保留）" -ForegroundColor Yellow
