param(
    [switch]$Build
)

$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot

# Docker Desktop 安装/更新后会把 docker.exe 写进用户级 PATH，
# 但已经打开的终端继承的是旧环境，直接调用会 CommandNotFoundException。
# 这里先按 PATH 找，找不到再去常见安装位置找一圈。
function Resolve-DockerCommand {
    $command = Get-Command docker -CommandType Application -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if ($command) { return $command.Source }

    $candidates = @(
        (Join-Path $env:LOCALAPPDATA "Programs\DockerDesktop\resources\bin\docker.exe"),
        (Join-Path $env:ProgramFiles "Docker\Docker\resources\bin\docker.exe"),
        (Join-Path $env:ProgramW6432 "Docker\Docker\resources\bin\docker.exe")
    )
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) { return $candidate }
    }
    return $null
}

$docker = Resolve-DockerCommand
if (-not $docker) {
    Write-Host "未找到 docker 命令，无法启动。" -ForegroundColor Red
    Write-Host ""
    Write-Host "如果 Docker Desktop 刚刚安装或更新过，当前终端可能还是旧的环境变量。" -ForegroundColor Yellow
    Write-Host "处理方法（任选其一）："
    Write-Host "  1. 关闭本窗口，重新打开 PowerShell 后再次运行 .\start.ps1" -ForegroundColor Cyan
    Write-Host "  2. 在本窗口先补上 PATH 再运行：" -ForegroundColor Cyan
    Write-Host '     $env:Path = "C:\Users\<你>\AppData\Local\Programs\DockerDesktop\resources\bin;" + $env:Path' -ForegroundColor DarkGray
    exit 1
}

# docker 找到了，引擎没起来时 compose 会抛一堆连接错误，这里先给一句明确提示。
$engineReady = $false
try {
    & $docker info --format '{{.ServerVersion}}' 2>&1 | Out-Null
    $engineReady = ($LASTEXITCODE -eq 0)
} catch {
    $engineReady = $false
}
if (-not $engineReady) {
    Write-Host "Docker 引擎没有响应，请先启动 Docker Desktop，等状态显示 Running 后重试。" -ForegroundColor Red
    exit 1
}

$dockerOnPath = $null -ne (Get-Command docker -CommandType Application -ErrorAction SilentlyContinue)
if (-not $dockerOnPath) {
    Write-Host "提示: docker 不在当前 PATH 中，已改用 $docker" -ForegroundColor DarkGray
    Write-Host "      重开一个终端即可恢复正常。" -ForegroundColor DarkGray
}

# 默认只启动，不重建（镜像不存在时 Compose 会自动构建）。
# 代码改动后需要重建镜像时运行: .\start.ps1 -Build
if ($Build) {
    Write-Host "正在构建并启动项目管理系统..." -ForegroundColor Cyan
    & $docker compose up -d --build
} else {
    Write-Host "正在启动项目管理系统..." -ForegroundColor Cyan
    & $docker compose up -d
}
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "启动失败，请查看上面的错误信息（常见原因：端口被占用、镜像构建失败）。" -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host ""
Write-Host "系统地址: http://localhost:8088" -ForegroundColor Green
Write-Host "默认账号: admin / Admin@12345 (首次登录会强制修改密码)" -ForegroundColor Yellow
Write-Host "停止服务: docker compose down" -ForegroundColor DarkGray
Write-Host "清空数据后重启: docker compose down -v; docker compose up -d --build" -ForegroundColor DarkGray
