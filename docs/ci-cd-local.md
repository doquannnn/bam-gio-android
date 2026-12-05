# CI/CD chạy local

Quy trình: **Claude test trước → Quan test bản Dev trên máy → Quan đồng ý → mới build bản chính.**
Script nằm ở `scripts/`, tự tìm JDK 21 trong `~/.jdks` (hoặc dùng `JAVA_HOME` đang đặt).
CI trên cloud (GitHub Actions) là phần riêng ở `.github/workflows/`.

| Bước | Lệnh | Việc làm |
| --- | --- | --- |
| 1. CI | `scripts/ci-local.sh` | Unit test, lint, build debug + APK test, build release (chỉ kiểm tra build được). `--quick` bỏ release |
| 2. Cài Dev | `scripts/install-dev.sh` | Build rồi cài **Bấm Giờ Dev** (`com.doquan.bamgio.debug`) lên máy thật, chạy instrumentation, mở app. `--no-test`, `--no-build` |
| 3. Quan test | trên máy | Thử bản Dev, báo đồng ý hoặc cần sửa |
| 4. Bản chính | `scripts/release-local.sh --approved` | Chỉ từ `main` sạch, khớp `origin/main`, có `keystore.properties`; chạy lại CI rồi lưu APK đã ký vào `artifacts/release/` kèm `.sha256`. `--install` để cài bản chính |

Ghi chú:

- Không dùng emulator và `connectedAndroidTest` (task đó gỡ app). Nhiều máy cắm cùng lúc thì đặt
  `ANDROID_SERIAL=<serial>`.
- `am instrument` trả mã 0 cả khi test fail, nên `install-dev.sh` đọc dòng `OK (` để quyết định.
- ColorOS hỏi xác nhận mỗi lần cài và chặn chạm giả lập trên hộp cấp quyền: bấm tay trên máy.
- `--approved` là lời nhắc cho người chạy, không thay cho việc Quan đồng ý.
