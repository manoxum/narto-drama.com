COMPOSE_ENV ?= $(if $(wildcard .runtime/docker.env),.runtime/docker.env,.env)
COMPOSE_FILES ?= -f compose.yml -f compose.bindnet.yml
COMPOSE = docker compose --env-file $(COMPOSE_ENV) $(COMPOSE_FILES)

.PHONY: install check backend-check frontend-check integration e2e live-check source-audit build start stop logs sync dev-backend dev-frontend
install:
	cd services/backend && go mod download
	cd services/frontend && npm ci
check:
	./scripts/quality/gates.sh
backend-check:
	cd services/backend && go vet ./... && go test ./... && go test -race ./...
frontend-check:
	cd services/frontend && npm run typecheck && npm run lint && npm test && npm run build
integration:
	@test -n "$$TEST_DATABASE_URL" || (echo 'Set TEST_DATABASE_URL to a dedicated test database'; exit 1)
	cd services/backend && go test -race -run PostgreSQL ./...
e2e:
	cd services/frontend && npm run e2e
live-check:
	cd services/backend && LIVE_SOURCE=1 go test -run TestLiveSource -v ./internal/source
source-audit:
	cd services/backend && LIVE_SOURCE=1 LIVE_SOURCE_AUDIT=1 go test -timeout 30m -count=1 -run TestLiveSourcePlaybackCoverage -v ./internal/source
build: check
	$(COMPOSE) build
start:
	$(COMPOSE) up -d --wait
stop:
	$(COMPOSE) stop
logs:
	$(COMPOSE) logs -f --tail=100
sync:
	$(COMPOSE) exec backend /app/sync
dev-backend:
	cd services/backend && go run ./cmd/api
dev-frontend:
	cd services/frontend && npm run dev

.PHONY: android-check android-install android-connect-wifi android-devices android-forget-device android-adb android-device android-live brand bindnet-plan bindnet-register
export ADB_SERIAL
export ANDROID_SERIAL
export ADB_WIFI_PORT
android-install:
	python3 scripts/android/adb.py install
android-connect-wifi:
	python3 scripts/android/adb.py wifi
android-devices:
	python3 scripts/android/adb.py devices
android-forget-device:
	python3 scripts/android/adb.py forget
android-adb:
	python3 scripts/android/adb.py adb $(ARGS)
android-check:
	cd services/android && ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
android-device:
	./scripts/quality/android-device.sh
android-live:
	LIVE_ANDROID=1 ./scripts/quality/android-device.sh
brand:
	python3 scripts/branding/generate.py
	node scripts/branding/render.mjs
bindnet-plan:
	python3 ../bindnet/scripts/narto/provision.py
bindnet-register:
	python3 ../bindnet/scripts/narto/provision.py --apply

.PHONY: pairing-live
pairing-live:
	python3 scripts/android/adb.py run env NODE_EXTRA_CA_CERTS=services/android/app/src/main/res/raw/bindnet_ca.crt node scripts/pairing/verify.mjs
