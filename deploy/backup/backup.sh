#!/bin/sh
set -eu

BASE_DIR="${BACKUP_DIR:-/backups}"
RETAIN_DAYS="${BACKUP_RETAIN_DAYS:-30}"
STAMP="$(date +%Y%m%d-%H%M%S)"
TARGET="$BASE_DIR/$STAMP"
MINIO_BUCKET="${MINIO_BUCKET:-pms-attachments}"

s3() {
  rclone "$@" \
    --s3-provider Minio \
    --s3-endpoint "$MINIO_ENDPOINT" \
    --s3-access-key-id "$MINIO_ACCESS_KEY" \
    --s3-secret-access-key "$MINIO_SECRET_KEY" \
    --s3-region us-east-1
}

mkdir -p "$TARGET"

echo "[$(date -Iseconds)] dumping database $DB_NAME"
pg_dump -h "$DB_HOST" -p "${DB_PORT:-5432}" -U "$DB_USER" -d "$DB_NAME" -Fc > "$TARGET/db.dump"

echo "[$(date -Iseconds)] mirroring attachments from $MINIO_BUCKET"
if s3 lsf ":s3:$MINIO_BUCKET" >/dev/null 2>&1; then
  s3 sync ":s3:$MINIO_BUCKET" "$TARGET/attachments" --create-empty-src-dirs \
    || echo "[$(date -Iseconds)] WARN: attachment sync failed"
else
  echo "[$(date -Iseconds)] WARN: object storage unreachable; skipped attachments (local storage mode?)"
  rmdir "$TARGET/attachments" 2>/dev/null || true
fi

cat > "$TARGET/manifest.txt" <<EOF
created_at=$(date -Iseconds)
database=$DB_NAME
bucket=$MINIO_BUCKET
pg_dump_format=custom
EOF

echo "[$(date -Iseconds)] backup completed: $TARGET"
find "$BASE_DIR" -mindepth 1 -maxdepth 1 -type d -mtime +"$RETAIN_DAYS" -exec rm -rf {} +
