#!/usr/bin/env bash
# 만료가 가까운 인증서만 갱신하고 nginx에 반영
set -euo pipefail
cd /opt/dongnea
docker compose run --rm -T certbot renew --quiet
docker compose exec -T nginx nginx -s reload
