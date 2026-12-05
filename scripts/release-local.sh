#!/usr/bin/env bash
# Build bản chính (release) — CHỈ chạy sau khi Quan đã test bản Dev và đồng ý.
# Yêu cầu: đang ở main, cây sạch, khớp origin/main, có keystore.properties, CI local qua.
#   scripts/release-local.sh --approved             # build + lưu APK vào artifacts/
#   scripts/release-local.sh --approved --install   # thêm: cài bản chính lên máy
source "$(dirname "$0")/_common.sh"

APPROVED=0; INSTALL=0
for arg in "$@"; do
  case "$arg" in
    --approved) APPROVED=1 ;;
    --install) INSTALL=1 ;;
    *) die "Tham số lạ: $arg" ;;
  esac
done
(( APPROVED )) || die "Bản chính chỉ build sau khi đã test bản Dev và đồng ý. Chạy lại với --approved."

step "Kiểm tra git"
[[ "$(git rev-parse --abbrev-ref HEAD)" == "main" ]] || die "Phải ở nhánh main."
[[ -z "$(git status --porcelain)" ]] || die "Còn thay đổi chưa commit."
git fetch -q origin main
[[ "$(git rev-parse HEAD)" == "$(git rev-parse origin/main)" ]] || die "main chưa khớp origin/main (pull/push trước)."
[[ -f keystore.properties ]] || die "Thiếu keystore.properties: bản chính sẽ bị ký bằng khoá debug."
ok "main sạch tại $(git rev-parse --short HEAD)"

step "CI local đầy đủ"
"$ROOT/scripts/ci-local.sh"

version="$(grep -m1 'versionName' app/build.gradle.kts | sed -E 's/.*"(.*)".*/\1/')"
code="$(grep -m1 'versionCode' app/build.gradle.kts | sed -E 's/[^0-9]*([0-9]+).*/\1/')"
out_dir="artifacts/release"
mkdir -p "$out_dir"
name="bamgio-$version-$code-$(git rev-parse --short HEAD).apk"
cp "$RELEASE_APK" "$out_dir/$name"
( cd "$out_dir" && sha256sum "$name" > "$name.sha256" )
ok "Bản chính: $out_dir/$name"

if (( INSTALL )); then
  ensure_device
  step "Cài bản chính $APP_ID"
  adb install -r "$out_dir/$name"
  ok "Đã cài bản chính"
fi
