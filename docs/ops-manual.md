# 运维手册

## 1. 组件与端口

| 组件 | 镜像/构建 | 端口 | 说明 |
| --- | --- | --- | --- |
| nginx | `deploy/nginx/Dockerfile` | 80/443 | TLS、SPA、`/api` 反代 |
| backend | `backend/Dockerfile` | 8080（仅内网） | Spring Boot |
| postgres | `postgres:16-alpine` | 5432（仅内网） | 业务库 |
| redis | `redis:7-alpine` | 6379（仅内网） | 会话、登录限流 |
| minio（可选） | `minio/minio` | 9000/9001 | S3 兼容对象存储 |
| backup（可选） | `deploy/backup` | - | 每日 02:00 备份 |

只有 nginx 映射宿主机端口。

## 2. 环境变量

### 后端

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | postgres / 5432 / pms | PostgreSQL |
| `DB_USER` / `DB_PASSWORD` | pms / pms | 数据库账号 |
| `REDIS_HOST` / `REDIS_PORT` | redis / 6379 | Redis |
| `MINIO_ENDPOINT` | http://minio:9000 | S3 兼容地址 |
| `MINIO_ACCESS_KEY` / `MINIO_SECRET_KEY` | - | 对象存储密钥 |
| `MINIO_BUCKET` | pms-attachments | 附件桶（启动时自动创建） |
| `STORAGE_TYPE` | minio | `minio` 或 `local` |
| `STORAGE_LOCAL_DIR` | /data/attachments | 本地附件目录 |
| `BOOTSTRAP_ADMIN_USERNAME` | admin | 首次启动创建的管理员 |
| `BOOTSTRAP_ADMIN_PASSWORD` | Admin@12345 | **必须修改** |
| `SESSION_COOKIE_SECURE` | false（prod 强制 true） | HTTPS Cookie |
| `UPLOAD_MAX_MB` | 50 | 单附件上限 |
| `APP_TIMEZONE` | Asia/Shanghai | 业务日期时区 |
| `OPENAPI_ENABLED` | true（prod false） | Swagger 开关 |

### 前端构建

| 变量 | 默认 | 说明 |
| --- | --- | --- |
| `VITE_API_TARGET` | http://localhost:8080 | 仅 Vite 开发代理使用 |

## 3. 首次部署

```bash
cp deploy/.env.example deploy/.env
# 编辑 deploy/.env：数据库、MinIO、管理员密码
mkdir -p deploy/certs
# 放入 fullchain.pem / privkey.pem（测试可用 deploy/scripts/gen-self-signed-cert.sh）

docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env \
  --profile minio up -d --build
```

仅使用本地附件存储（不使用 MinIO）：

```bash
STORAGE_TYPE=local docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/.env up -d --build
```

> MinIO 公共镜像在部分网络/时间点已不可获取。若拉取失败，可使用企业内已有的 S3 兼容服务（设置 `MINIO_ENDPOINT` 指向它），或采用 `STORAGE_TYPE=local`。Compose 中 MinIO 已改为可选 profile。

首次登录后系统强制修改密码。

## 4. TLS

- 生产证书放置：`deploy/certs/fullchain.pem`、`deploy/certs/privkey.pem`。
- 自签脚本仅用于内网测试，浏览器会提示不受信。
- 80 端口仅保留 ACME 校验路径，其余 301 到 HTTPS。
- 替换证书后：`docker compose -f deploy/docker-compose.prod.yml restart nginx`。

## 5. 备份与恢复

### 5.1 启用每日备份

```bash
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env \
  --profile minio --profile backup up -d
```

备份容器每日 02:00 执行 `backup.sh`：

1. `pg_dump -Fc` 到 `/backups/<timestamp>/db.dump`
2. `rclone sync` 同步 S3 附件桶（不可达时跳过并记录 WARN）
3. 清理超过 `BACKUP_RETAIN_DAYS`（默认 30 天）的目录

手动执行：

```bash
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env \
  run --rm backup /usr/local/bin/backup.sh
```

备份卷：`pms_backups`。建议定期将备份同步到另一台主机或对象存储。

### 5.2 本地附件模式

`STORAGE_TYPE=local` 时附件在 `pms_attachmentdata` 卷。备份需额外导出：

```bash
docker run --rm -v pms_attachmentdata:/data -v "$PWD:/out" alpine \
  tar czf /out/attachments-$(date +%Y%m%d).tar.gz -C /data .
```

### 5.3 恢复

```bash
# 1. 停止后端，避免写入
docker compose -f deploy/docker-compose.prod.yml stop backend

# 2. 恢复数据库与对象存储（backup 服务声明了 profile，必须显式启用）
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env \
  --profile backup run --rm backup /usr/local/bin/restore.sh /backups/<timestamp>

# 3. 启动
docker compose -f deploy/docker-compose.prod.yml start backend
```

恢复脚本使用 `pg_restore --clean --if-exists`，会覆盖当前数据，务必确认。

本地附件模式（`STORAGE_TYPE=local`）的附件不在上述恢复范围内，需要单独还原卷：

```bash
docker run --rm -v pms_attachmentdata:/data -v "$PWD:/out" alpine \
  sh -c 'rm -rf /data/* && tar xzf /out/attachments-<日期>.tar.gz -C /data'
```

## 6. 健康检查与日志

- 健康：`GET /actuator/health`（经 Nginx 代理到后端，仅内网建议）。
- 容器健康状态：`docker ps` 中 backend 的 healthcheck 使用 `/actuator/health`。
- 日志：`docker logs -f pms-backend`；生产使用 JSON 日志（logstash encoder），字段包含 `level`、`message`、`logger`。
- 请求追踪：响应头 `X-Request-Id`，日志 MDC 同步。

## 7. 升级与回滚

```bash
git pull
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env \
  --profile minio up -d --build
```

- Flyway 迁移只向前执行；升级前务必备份。
- 回滚镜像时若已执行新迁移，旧代码可能不兼容，建议用备份恢复数据库到升级前。
- 前端静态资源随 nginx 镜像一起构建。

## 8. 常见问题

| 现象 | 排查 |
| --- | --- |
| 登录 403 且 code=`PASSWORD_CHANGE_REQUIRED` | 首次登录/被重置，先访问 `/change-password` |
| 登录 429 `LOGIN_LOCKED` | 15 分钟内失败 5 次，等待或清理 Redis `pms:login:*` |
| 附件上传 415 | 扩展名或 Tika 检测类型不在白名单 |
| 附件上传 503 | 对象存储不可达；改用 `STORAGE_TYPE=local` 或修复 MinIO |
| 附件上传 413 | 超过 `UPLOAD_MAX_MB` / Nginx `client_max_body_size` |
| 项目日期整体偏移一天 | 检查后端 `APP_TIMEZONE` 与前端是否误用 `new Date('YYYY-MM-DD')` |
| 私有时项目 404 | 非成员/非管理员按设计隐藏 |
| 会话频繁失效 | 检查 Redis 与 `SESSION_TTL`（默认 8h） |
| Nginx 启动失败 | 证书文件缺失或权限；先放置证书 |
| MinIO 镜像拉取失败 | 使用内网 S3 服务或 `STORAGE_TYPE=local` |

## 9. 安全基线

- 全部生产密码使用随机强密码，`deploy/.env` 不入库。
- 仅暴露 443；数据库/Redis/MinIO 不映射宿主机端口。
- 会话 Cookie：HttpOnly、SameSite=Lax、生产 Secure。
- CSRF 双提交 Cookie；所有写请求校验。
- 附件类型与大小双重校验；下载经权限检查，无预签名外链。
- 建议在边界增加访问控制（VPN/办公网）与 fail2ban 类防护。
