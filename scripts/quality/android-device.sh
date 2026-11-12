#!/usr/bin/env bash
set -euo pipefail
TASK_ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$TASK_ROOT/services/android"
ADB_SERIAL="$(python3 "$TASK_ROOT/scripts/android/adb.py" serial)"
export ADB_SERIAL ANDROID_SERIAL="$ADB_SERIAL"
adb_cmd=(adb -s "$ADB_SERIAL")
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
# Explicit APK replacement preserves user history; avoid UTP's uninstall cleanup.
"${adb_cmd[@]}" install -r app/build/outputs/apk/debug/app-debug.apk
"${adb_cmd[@]}" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# Wait for an app-owned foreground launch before starting instrumentation: some
# manufacturers defer a background launch and lose its result-watcher channel.
"${adb_cmd[@]}" shell am start -n studio.narto.android/.MainActivity >/dev/null
"${adb_cmd[@]}" shell monkey -p studio.narto.android -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
if [[ "${LIVE_ANDROID:-0}" == 1 ]]; then
  duration=240
  arguments=(-e live_source 1)
else
  duration=180
  arguments=(-e class studio.narto.android.storage.HistoryTest,studio.narto.android.storage.CatalogMigrationTest,studio.narto.android.source.MetadataCacheTest,studio.narto.android.source.DetailReloadTest,studio.narto.android.screen.ImagesRefreshTest,studio.narto.android.screen.FilterControlsTest,studio.narto.android.pairing.VaultTest,studio.narto.android.screen.ControlsTest,studio.narto.android.screen.CompactScreensTest,studio.narto.android.screen.CatalogSearchTest,studio.narto.android.screen.SearchResponsivenessTest,studio.narto.android.playback.RecoveryTest,studio.narto.android.playback.DecoderPolicyTest,studio.narto.android.playback.FullscreenTest,studio.narto.android.playback.AutoNextFullscreenTest,studio.narto.android.playback.EpisodeSwipeViewTest,studio.narto.android.playback.SubtitlesTest,studio.narto.android.offline.SavedSubtitleTest,studio.narto.android.playback.PlayerLayoutTest,studio.narto.android.playback.PlaybackStatusTest,studio.narto.android.screen.EpisodeGridTest,studio.narto.android.offline.OfflinePlaybackTest,studio.narto.android.offline.HlsOfflineTest,studio.narto.android.offline.ProtectedEvictorTest,studio.narto.android.offline.OfflineRecoveryTest,studio.narto.android.offline.DownloadSettingsTest,studio.narto.android.offline.OfflineRetentionTest,studio.narto.android.offline.DownloadsScreenTest,studio.narto.android.offline.PreloadContinuationTest,studio.narto.android.home.HomeScreenTest,studio.narto.android.detail.DetailFeaturesTest,studio.narto.android.detail.DetailRefreshTest,studio.narto.android.browse.CatalogBackTest)
fi
status=0
instrument_output="$(mktemp)"
trap 'rm -f "$instrument_output"' EXIT
timeout "${duration}s" "${adb_cmd[@]}" shell am instrument -w "${arguments[@]}" studio.narto.android.test/androidx.test.runner.AndroidJUnitRunner >"$instrument_output" 2>&1 &
instrument_watcher=$!
# TCL can queue the instrumentation process after killing the foreground app.
# A normal foreground launch starts that same instrumented process; it does
# not clear data or change the device's lock/permissions.
sleep 2
if kill -0 "$instrument_watcher" 2>/dev/null && ! "${adb_cmd[@]}" shell pidof studio.narto.android >/dev/null; then
  "${adb_cmd[@]}" shell am start -W -n studio.narto.android/.MainActivity >/dev/null
fi
wait "$instrument_watcher" || status=$?
result="$(cat "$instrument_output")"
printf '%s\n' "$result"
if [[ "$status" != 0 || "$result" != *"OK ("* || "$result" == *"FAILURES!!!"* || "$result" == *"INSTRUMENTATION_FAILED"* ]]; then
  echo "Android instrumentation failed (status $status)" >&2
  exit 1
fi
