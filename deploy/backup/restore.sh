#!/bin/sh
# DANGEROUS: restores database and attachments. Stop the backend first.
# Usage: restore.sh /backups/20260101-020000
set -eu

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <backup-directory>" >&2
  exit 1
fi

SOURCE="$1"
if [ ! -f "$SOURCE/db.dump" ]; then
  echo "db.dump not found under $SOURCE" >&2
  exit 1
fi

MINIO_BUCKET="${MINIO_BUCKET:-pms-attachments}"

s3() {
  rclone "$@" \
    --s3-provider Minio \
    --s3-endpoint "$MINIO_ENDPOINT" \
    --s3-access-key-id "$MINIO_ACCESS_KEY" \
    --s3-secret-access-key "$MINIO_SECRET_KEY" \
    --s3-region us-east-1
}

echo "[$(date -Iseconds)] restoring database $DB_NAME from $SOURCE/db.dump"
pg_restore -h "$DB_HOST" -p "${DB_PORT:-5432}" -U "$DB_USER" -d "$DB_NAME" \
  --clean --if-exists --no-owner "$SOURCE/db.dump"

if [ -d "$SOURCE/attachments" ]; then
  echo "[$(date -Iseconds)] restoring attachments to $MINIO_BUCKET"
  s3 mkdir ":s3:$MINIO_BUCKET" >/dev/null 2>&1 || true
  s3 sync "$SOURCE/attachments" ":s3:$MINIO_BUCKET" --create-empty-src-dirs >/dev/null
fi

echo "[$(date -Iseconds)] restore completed"
