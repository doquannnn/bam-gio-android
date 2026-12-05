# AGENTS.md

Hướng dẫn chính cho agent làm việc trong repo Android này. `CLAUDE.md` trỏ về đây.

## Phạm vi

- App Android native Kotlin + Jetpack Compose, port từ `doquannnn/bam-gio-ios`. Xem `README.md`.
- Không thêm thư viện ngoài AndroidX/Compose/Health Connect.

## Quy tắc kỹ thuật

- Đồng hồ tính từ mốc thời gian (epoch ms), không cộng dồn tick. Logic thời gian chỉ ở `model/`,
  có unit test JVM; mọi thay đổi hành vi phải thêm test tương ứng.
- Thông báo Live Update: giây đếm ngược do chronometer của hệ thống tự chạy. Khi đang chạy,
  đăng lại tối đa mỗi giây một lần (thanh tiến độ lấp đầy dần); tạm dừng thì chỉ đăng lại
  khi người dùng điều khiển.
- Chỉ xin quyền ghi Health Connect (`WRITE_EXERCISE`); không đọc dữ liệu sức khoẻ.
- Chuỗi giao diện tiếng Anh; tên app "Bấm Giờ"; comment/tài liệu tiếng Việt.
- Tiếng tích không xin audio focus (không làm dừng nhạc app khác).

## Design system

- Theo `docs/android-ui-foundation.md` (Google Health / GM3, sáng + tối). Token chỉ ở `ui/theme/`.
- Màn hình nhận giá trị + callback, không đọc store. Component mới vào `BamComponents.kt`.
- Mỗi màn có `@Preview` sáng, tối, 320dp, cỡ chữ 2x. Vùng chạm ≥ 48dp.

## Kiểm tra trước khi commit

1. `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
2. Cài lên máy thật và chạy instrumentation theo `README.md` (không dùng `connectedAndroidTest`,
   không dùng emulator).
3. Ghi rõ phần chưa kiểm tra trên máy thật (chạy nền lâu, tối ưu pin của hãng, TalkBack…).
4. CI (`android-ci.yml`) phải xanh trên PR. Bản chính chỉ build bằng workflow chạy tay
   `android-release.yml` sau khi Quan duyệt; không thêm trigger tự động cho workflow này.
