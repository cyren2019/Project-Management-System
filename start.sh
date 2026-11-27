#!/bin/sh
set -eu
cd "$(dirname "$0")"

echo "正在构建并启动项目管理系统..."
docker compose up -d --build

echo ""
echo "系统地址: http://localhost:8088"
echo "默认账号: admin / Admin@12345 (首次登录会强制修改密码)"
echo "停止服务: docker compose down"
echo "清空数据后重启: docker compose down -v && docker compose up -d --build"
