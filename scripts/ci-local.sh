#!/usr/bin/env bash
# CI local: unit test → lint → build debug (+ APK test) → build release.
# Giống bước 1 trong AGENTS.md. Dùng trước mỗi commit/PR.
#   scripts/ci-local.sh            # đủ bước
#   scripts/ci-local.sh --quick    # bỏ build release (nhanh hơn khi đang sửa)
source "$(dirname "$0")/_common.sh"

QUICK=0
[[ "${1:-}" == "--quick" ]] && QUICK=1

ensure_jdk
step "JDK: $JAVA_HOME"

tasks=(:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest)
(( QUICK )) || tasks+=(:app:assembleRelease)

step "Gradle: ${tasks[*]}"
start=$(date +%s)
./gradlew --console=plain "${tasks[@]}"

ok "Xong sau $(( $(date +%s) - start ))s"
echo "  Báo cáo test: app/build/reports/tests/testDebugUnitTest/index.html"
echo "  Báo cáo lint: app/build/reports/lint-results-debug.html"
echo "  APK debug:    $DEBUG_APK"
(( QUICK )) || echo "  APK release:  $RELEASE_APK (chưa phát hành, chỉ kiểm tra build được)"
