param(
    [switch]$Build
)

$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot

# 默认只启动，不重建（镜像不存在时 Compose 会自动构建）。
# 代码改动后需要重建镜像时运行: .\start.ps1 -Build
if ($Build) {
    Write-Host "正在构建并启动项目管理系统..." -ForegroundColor Cyan
    docker compose up -d --build
} else {
    Write-Host "正在启动项目管理系统..." -ForegroundColor Cyan
    docker compose up -d
}

Write-Host ""
Write-Host "系统地址: http://localhost:8088" -ForegroundColor Green
Write-Host "默认账号: admin / Admin@12345 (首次登录会强制修改密码)" -ForegroundColor Yellow
Write-Host "停止服务: docker compose down" -ForegroundColor DarkGray
Write-Host "清空数据后重启: docker compose down -v; docker compose up -d --build" -ForegroundColor DarkGray
