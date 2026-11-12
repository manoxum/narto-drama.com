#!/usr/bin/env bash
# Exercise the real proxy while Docker DNS moves backend to a different IP.
set -euo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
PREFIX="narto-proxy-test-$$"
IMAGE="nginxinc/nginx-unprivileged:1.28-alpine"
CONFIG="${PROXY_CONFIG:-$ROOT/docker/nginx.conf}"
cleanup() {
  docker rm -f "$PREFIX-proxy" "$PREFIX-first" "$PREFIX-next" >/dev/null 2>&1 || true
  docker network rm "$PREFIX" >/dev/null 2>&1 || true
}
trap cleanup EXIT
# Start both targets first so their addresses are guaranteed to differ.
docker network create "$PREFIX" >/dev/null
for target in first next; do
  docker run -d --name "$PREFIX-$target" --network "$PREFIX" "$IMAGE" >/dev/null
done
docker network disconnect "$PREFIX" "$PREFIX-first"
docker network connect --alias backend "$PREFIX" "$PREFIX-first"
docker run -d --name "$PREFIX-proxy" --network "$PREFIX" \
  -v "$CONFIG:/etc/nginx/conf.d/default.conf:ro" "$IMAGE" >/dev/null
# /api/ goes through the upstream; the target's default nginx returns 404,
# which is distinguishable from a proxy connection failure (502).
status() {
  docker exec "$PREFIX-proxy" sh -c \
    'wget -T 1 -S -O /dev/null http://127.0.0.1:8080/api/health 2>&1 || true' | sed -n 's/.*HTTP\/1.1 \([0-9]*\).*/\1/p' | head -1
}
for _ in $(seq 1 15); do
  if [[ "$(status)" == 404 ]]; then break; fi
  sleep 1
done
[[ "$(status)" == 404 ]]
NEXT_IP=$(docker inspect --format '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$PREFIX-next")
docker stop "$PREFIX-first" >/dev/null
docker network disconnect "$PREFIX" "$PREFIX-first"
docker network disconnect "$PREFIX" "$PREFIX-next"
docker network connect --ip "$NEXT_IP" --alias backend "$PREFIX" "$PREFIX-next"
for _ in $(seq 1 20); do
  if [[ "$(status)" == 404 ]]; then
    echo 'PASS: proxy recovered after backend address changed'
    exit 0
  fi
  sleep 1
done
echo 'FAIL: proxy retained the old backend address' >&2
exit 1
