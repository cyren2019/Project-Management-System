#!/bin/sh
set -eu
cd "$(dirname "$0")"

if ! command -v docker >/dev/null 2>&1; then
  echo "未找到 docker 命令，请先安装并启动 Docker Desktop / Docker Engine。" >&2
  exit 1
fi

# 默认只启动，不重建（镜像不存在时 Compose 会自动构建）。
# 代码改动后需要重建镜像时运行: ./start.sh --build
if [ "${1:-}" = "--build" ]; then
  echo "正在构建并启动项目管理系统..."
  docker compose up -d --build
else
  echo "正在启动项目管理系统..."
  docker compose up -d
fi

echo ""
echo "系统地址: http://localhost:8088"
echo "默认账号: admin / Admin@12345 (首次登录会强制修改密码)"
echo "停止服务: docker compose down"
echo "清空数据后重启: docker compose down -v && docker compose up -d --build"
