$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot

Write-Host "正在构建并启动项目管理系统..." -ForegroundColor Cyan
docker compose up -d --build

Write-Host ""
Write-Host "系统地址: http://localhost:8088" -ForegroundColor Green
Write-Host "默认账号: admin / Admin@12345 (首次登录会强制修改密码)" -ForegroundColor Yellow
Write-Host "停止服务: docker compose down" -ForegroundColor DarkGray
Write-Host "清空数据后重启: docker compose down -v; docker compose up -d --build" -ForegroundColor DarkGray
