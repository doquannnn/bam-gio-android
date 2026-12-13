#!/usr/bin/env bash
# Cài bản debug "Bấm Giờ Dev" (com.doquan.bamgio.debug) lên máy thật và chạy test instrumentation.
# Không dùng connectedAndroidTest (task đó gỡ app, mất cài đặt/quyền). Không đụng bản chính.
#   scripts/install-dev.sh              # build + cài + chạy instrumentation
#   scripts/install-dev.sh --no-test    # chỉ build + cài, mở app
#   scripts/install-dev.sh --no-build   # dùng APK đã build sẵn
# Máy phải mở khoá. ColorOS sẽ hỏi xác nhận cài trên máy: bấm tay.
source "$(dirname "$0")/_common.sh"

RUN_TEST=1; BUILD=1
for arg in "$@"; do
  case "$arg" in
    --no-test) RUN_TEST=0 ;;
    --no-build) BUILD=0 ;;
    *) die "Tham số lạ: $arg" ;;
  esac
done

ensure_device

if (( BUILD )); then
  ensure_jdk
  step "Build APK debug + APK test"
  ./gradlew --console=plain :app:assembleDebug :app:assembleDebugAndroidTest
fi
[[ -f "$DEBUG_APK" ]] || die "Chưa có $DEBUG_APK"

step "Cài Bấm Giờ Dev (xác nhận trên máy nếu được hỏi)"
adb install -r "$DEBUG_APK"
ok "Đã cài $DEV_ID"

if (( RUN_TEST )); then
  [[ -f "$TEST_APK" ]] || die "Chưa có $TEST_APK"
  step "Cài APK test"
  adb install -r "$TEST_APK"
  step "Chạy instrumentation (máy phải mở khoá)"
  out="$(adb shell am instrument -w "$DEV_ID.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')"
  echo "$out"
  # am instrument trả mã 0 cả khi test fail, nên đọc kết quả từ output.
  grep -q '^OK (' <<<"$out" || die "Instrumentation có test fail hoặc không chạy được."
  ok "Instrumentation qua"
fi

step "Mở Bấm Giờ Dev"
adb shell monkey -p "$DEV_ID" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
ok "Sẵn sàng để Quan test bản Dev trên máy"
