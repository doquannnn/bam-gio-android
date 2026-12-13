# Hàm dùng chung cho các script CI local. Được `source`, không chạy trực tiếp.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

APP_ID="com.doquan.bamgio"
DEV_ID="$APP_ID.debug"
DEBUG_APK="app/build/outputs/apk/debug/app-debug.apk"
TEST_APK="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
RELEASE_APK="app/build/outputs/apk/release/app-release.apk"

step() { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }
ok()   { printf '\033[1;32m✓ %s\033[0m\n' "$*"; }
die()  { printf '\033[1;31m✗ %s\033[0m\n' "$*" >&2; exit 1; }

# JDK có javac: ưu tiên JAVA_HOME đang đặt, rồi JDK 21 trong ~/.jdks (JDK hệ thống chỉ là JRE).
ensure_jdk() {
  if [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/javac" ]]; then return; fi
  local jdk
  jdk="$(ls -d "$HOME"/.jdks/jdk-21* 2>/dev/null | sort -V | tail -1 || true)"
  [[ -n "$jdk" && -x "$jdk/bin/javac" ]] || die "Không tìm thấy JDK có javac. Đặt JAVA_HOME tới JDK 17+."
  export JAVA_HOME="$jdk"
}

# Chọn đúng một máy thật qua adb (hoặc ANDROID_SERIAL nếu đã đặt). Không dùng emulator.
ensure_device() {
  command -v adb >/dev/null || die "Thiếu adb."
  if [[ -n "${ANDROID_SERIAL:-}" ]]; then
    adb -s "$ANDROID_SERIAL" get-state >/dev/null 2>&1 || die "Máy $ANDROID_SERIAL không kết nối."
    return
  fi
  mapfile -t devices < <(adb devices | awk 'NR>1 && $2=="device" && $1 !~ /^emulator-/ {print $1}')
  case ${#devices[@]} in
    0) die "Không có máy thật nào qua adb. Cắm cáp/bật gỡ lỗi USB hoặc ghép nối Wi-Fi rồi chạy lại." ;;
    1) export ANDROID_SERIAL="${devices[0]}" ;;
    *) die "Có nhiều máy: ${devices[*]}. Đặt ANDROID_SERIAL=<serial> để chọn." ;;
  esac
  ok "Máy: $ANDROID_SERIAL ($(adb shell getprop ro.product.model | tr -d '\r'))"
}
