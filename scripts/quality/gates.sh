#!/usr/bin/env bash
set -euo pipefail
TASK_ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
python3 "$TASK_ROOT/scripts/quality/structure.py"
python3 -m unittest discover -s "$TASK_ROOT/scripts/android" -p '*_test.py'
cd "$TASK_ROOT/services/backend"
if [[ -n "$(gofmt -l .)" ]]; then
  echo 'Go formatting gate failed' >&2
  exit 1
fi
go vet ./...
go test ./...
go test -race ./...
go build ./cmd/api ./cmd/sync
cd "$TASK_ROOT/services/frontend"
npm run format:check
npm run typecheck
npm run lint
npm test -- --run
npm run build
