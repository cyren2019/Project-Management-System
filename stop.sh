#!/bin/sh
set -eu
cd "$(dirname "$0")"

# Keeps database/attachment volumes; use `docker compose down -v` to delete data.
docker compose down
echo "服务已停止（数据保留）"
