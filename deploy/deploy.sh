#!/usr/bin/env bash
# 사용법: bash deploy.sh 이미지태그   (예: bash deploy.sh 12-a1b2c3d)
set -euo pipefail

TAG="$1"
IMAGE="dongnea-be"
cd "${APP_DIR:-/opt/dongnea}"
exec 9> .deploy.lock && flock 9        # 배포가 동시에 두 번 돌지 않게 함

ACTIVE="nginx/active/app.conf"
if grep -q "app-blue" "$ACTIVE"; then OLD=blue NEW=green; else OLD=green NEW=blue; fi
echo "현재: $OLD / 새 버전: $NEW ($TAG)"

# 1) 새 버전을 옆에 하나 더 실행 (사용자는 아직 기존 버전에 접속)
docker tag "$IMAGE:$TAG" "$IMAGE:$NEW"
docker compose up -d --no-deps --force-recreate "app-$NEW"

# 2) 새 버전이 정상 응답할 때까지 최대 약 2분 대기
OK=""
for i in $(seq 1 40); do
  if docker compose exec -T "app-$NEW" \
      wget -qO- http://127.0.0.1:8080/api/healthCheck > /dev/null 2>&1; then
    OK=yes; break
  fi
  sleep 3
done
if [ -z "$OK" ]; then
  echo "새 버전이 켜지지 않아 배포를 중단합니다. 기존 $OLD 버전은 그대로입니다."
  docker compose logs --tail 80 "app-$NEW"
  docker compose stop "app-$NEW"
  exit 1
fi

# 3) 실제 마운트된 설정의 영수증 경로만 교체한다. 도메인과 인증서 등은 서버 설정을 유지한다.
configs=()
for file in nginx/conf.d/*.conf; do
  if grep -Eq '^[[:space:]]*include[[:space:]]+/etc/nginx/active/app\.conf;' "$file"; then
    configs+=("$file")
  fi
done
if (( ${#configs[@]} != 1 )); then
  echo "API 서버 설정 파일을 하나로 특정할 수 없습니다." >&2
  docker compose stop "app-$NEW"
  exit 1
fi
TLS=${configs[0]}
backup=$(mktemp -d)
cp -p "$TLS" "$backup/tls"
cp -p "$ACTIVE" "$backup/active"
rollback() {
  cp -p "$backup/tls" "$TLS"
  cp -p "$backup/active" "$ACTIVE"
  docker compose stop "app-$NEW"
}
trap rollback ERR
# 기존 경로의 별도 설정은 유지하고, 경로 자체가 없을 때만 템플릿 블록을 추가한다.
awk '
  /^[[:space:]]*location[[:space:]]+=[[:space:]]+\/api\/receipts[[:space:]]*\{/ {
    block=1
    if (NR != FNR) existing++
  }
  block {
    if (NR == FNR) snippet = snippet $0 ORS
    if (/^[[:space:]]*proxy_read_timeout[[:space:]]/) {
      if (NR == FNR) timeout=$0
      else next
    }
    if (NR != FNR) {
      lines[++n]=$0
      if (!inserted++) lines[++n]=timeout
    }
    if (/^[[:space:]]*}[[:space:]]*$/) {
      block=0
      if (NR == FNR) found++
    }
    next
  }
  NR != FNR {
    lines[++n]=$0
    if (/^[[:space:]]*include[[:space:]]+\/etc\/nginx\/active\/app\.conf;/) {
      anchors++
      anchor=n
    }
  }
  END {
    if (found != 1 || !timeout || anchors != 1 || existing > 1 || block) exit 1
    for (i=1; i<=n; i++) {
      print lines[i]
      if (i == anchor && !existing) printf "%s", snippet
    }
  }
' receipt-template.conf "$TLS" > "$backup/updated"
cat "$backup/updated" > "$TLS"
echo "set \$app_host app-$NEW;" > "$ACTIVE"
docker compose exec -T nginx nginx -t
docker compose exec -T nginx nginx -s reload
trap - ERR
rm -f "$backup/active" "$backup/tls" "$backup/updated"
rmdir "$backup"

# 4) 처리 중이던 요청이 끝나길 기다린 뒤 기존 버전 종료
sleep 10
docker compose stop "app-$OLD"

# 5) 되돌리기용으로 최근 이미지 5개만 보관
docker images "$IMAGE" --format '{{.Tag}}' | grep -E '^[0-9]+-' | tail -n +6 \
  | while read -r t; do docker image rm "$IMAGE:$t" || true; done
echo "배포 완료: $TAG"
