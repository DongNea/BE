#!/usr/bin/env bash
# DB를 압축 파일로 백업하고 7일이 지난 파일은 삭제
set -euo pipefail
cd /opt/dongnea
mkdir -p backup
FILE="backup/db-$(date +%Y%m%d-%H%M).sql.gz"
docker compose exec -T mysql sh -c \
  'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --single-transaction "$MYSQL_DATABASE"' \
  | gzip > "$FILE.tmp"
mv "$FILE.tmp" "$FILE"
find backup -name '*.sql.gz' -mtime +7 -delete
