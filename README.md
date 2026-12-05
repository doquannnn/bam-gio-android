# Bấm Giờ — Android native

Bản Android của [doquannnn/bam-gio-ios](https://github.com/doquannnn/bam-gio-ios): đồng hồ
tập luyện theo cấu trúc **chuẩn bị → rep → hiệp → nghỉ**. Kotlin + Jetpack Compose,
Material 3, giao diện theo design system của app **Google Health** (sáng và tối).

- Package: `com.doquan.bamgio` (bản debug: `com.doquan.bamgio.debug`, cài song song được).
- minSdk 28 (Android 9), targetSdk 37, compileSdk 37.2. Không dùng thư viện ngoài AndroidX/Compose.
- Chuỗi giao diện tiếng Anh như bản iOS; tên app "Bấm Giờ". Comment và tài liệu tiếng Việt.

## Tính năng (đối chiếu bản iOS)

| iOS | Android |
| --- | --- |
| Cài đặt rep/hiệp/thời gian, ô số sửa trực tiếp + nút −/+ giữ để lặp | Như iOS (`BamNumberStepper`) |
| Bắt đầu, tạm dừng, tiếp tục, bỏ qua pha, kết thúc (hộp xác nhận lưu/không lưu) | Như iOS |
| Màn Hoàn thành: tổng hiệp, thời gian, Go Again / Settings | Như iOS |
| Đồng hồ tính từ mốc thời gian; mở lại app khôi phục đúng pha | Như iOS (`WorkoutSession` lưu epoch ms trong SharedPreferences) |
| Tiếng tích 3-2-1 cuối mọi pha, thanh âm lượng, nút tắt tiếng, trộn với nhạc app khác | `TickPlayer` (AudioTrack, không xin audio focus nên Spotify/YouTube vẫn phát) |
| Live Activity + Dynamic Island | Thông báo **Live Update** (Android 16+): chip đồng hồ trên thanh trạng thái, thẻ trên màn hình khoá, thanh tiến độ kiểu thanh nhạc (màu pha, đầu thanh phát sáng, nhãn giờ hai đầu, lấp đầy mỗi giây), icon người đi bộ trên capsule, nút Pause/Skip. Máy cũ: thông báo thường có chronometer |
| Phiên HealthKit giữ app chạy nền | Foreground service (`specialUse`) + wake lock một phần khi đang chạy |
| Lưu buổi tập vào Sức khỏe (chỉ quyền ghi) | Lưu vào **Health Connect** (`WRITE_EXERCISE`, loại Strength training), công tắc "Save to Health Connect" |
| Keep screen on khi đang tập và app mở | `View.keepScreenOn` |

Khác biệt có chủ đích:

- Thiếu quyền Health Connect **vẫn bắt đầu được** (iOS cần HealthKit để chạy nền; Android
  dùng foreground service), app báo rõ buổi tập sẽ không được lưu.
- Thông báo có nút **Pause/Skip** (Live Activity iOS chỉ chạm để mở app).
- Tắt thông báo hoặc tắt "Live Updates" (ColorOS mặc định tắt cho app mới): app hiện cảnh báo
  kèm nút **Turn on** mở đúng trang cài đặt.
- Buổi tập hết giờ khi app ở nền: có thông báo "Done!" (iOS chỉ đóng Live Activity).

## Build và test

Cần JDK 17+ có `javac` (máy này dùng Temurin 21 ở `~/.jdks`; JDK 25 hệ thống chỉ là JRE)
và Android SDK (`local.properties`, không commit).

```sh
export JAVA_HOME=~/.jdks/jdk-21.0.13.1+2
./gradlew :app:testDebugUnitTest        # test logic (port từ Tests/main.swift của iOS)
./gradlew :app:lintDebug                # lint, lỗi thì build fail
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:assembleRelease          # R8 + shrink; ký bằng keystore.properties nếu có
```

Test trên máy thật (không dùng emulator). **Không dùng `connectedAndroidTest`**: task này gỡ app
sau khi chạy (mất cài đặt/quyền). Cài 2 APK rồi chạy instrumentation:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.doquan.bamgio.debug.test/androidx.test.runner.AndroidJUnitRunner
```

Máy phải mở khoá. Test tích hợp (`WorkoutFlowTest`) dùng store thật của bản debug: kết thúc
buổi tập đang chạy của bản debug, chạy buổi 5 giây, rồi khôi phục cài đặt. Test Health Connect
ghi một bản ghi rồi xoá ngay (cần đã cấp quyền ghi cho bản debug, nếu không thì bỏ qua).

ColorOS (OPPO) hỏi xác nhận mỗi lần `adb install` và **chặn chạm giả lập (adb input) trên hộp
cấp quyền** — chạm "Cho phép" bằng adb bị tính là từ chối. Cấp quyền bằng tay trên máy.

### Ký bản release

`keystore.properties` ở thư mục gốc (đã gitignore):

```properties
storeFile=keystore/bamgio-release.jks
storePassword=…
keyAlias=bamgio
keyPassword=…
```

Không có file này thì bản release ký bằng khoá debug (chỉ để cài thử).

## CI/CD (GitHub Actions)

- **Android CI** (`.github/workflows/android-ci.yml`): mỗi PR và mỗi push lên `main` chạy
  `testDebugUnitTest`, `lintDebug`, build debug + androidTest + release (ký khoá debug, chỉ để
  kiểm tra R8). Artifact `bamgio-debug-<sha>` chứa APK "Bấm Giờ Dev" và APK instrumentation để
  cài lên máy thật theo mục trên; artifact `reports` chứa báo cáo test/lint.
- **Android Release** (`.github/workflows/android-release.yml`): **chỉ chạy tay** (Actions →
  Android Release → Run workflow, nhánh `main`, tick ô xác nhận) sau khi Quan đã test bản debug
  và đồng ý. Ký bằng keystore trong secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
  `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`; thiếu secret thì dừng, không ký khoá debug.
  Xuất APK + AAB + `mapping.txt`. Không tự đăng lên cửa hàng.

## Cấu trúc

```
app/src/main/java/com/doquan/bamgio/
  model/        Workout.kt (lịch pha, phiên, tiếng tích, định dạng giờ), SessionCodec.kt
  data/         WorkoutStore.kt (nguồn trạng thái duy nhất), HealthConnectWriter.kt
  service/      WorkoutService.kt (foreground service, thông báo Live Update), TickPlayer.kt
  ui/theme/     BamTheme.kt (màu/khoảng cách/bo góc), BamType.kt (Google Sans Flex)
  ui/components BamComponents.kt
  ui/screens/   SettingsScreen.kt, WorkoutScreen.kt (kèm @Preview sáng/tối/320dp/chữ 2x)
  ui/BamGioRoot.kt, MainActivity.kt (luồng xin quyền), BamGioApp.kt
```

Design system: [docs/android-ui-foundation.md](docs/android-ui-foundation.md).
Đối chiếu nguồn iOS: [docs/ios-parity.md](docs/ios-parity.md).

## Giới hạn cần biết

- Tắt nguồn/khởi động lại máy, hoặc force stop app, dừng service; mở lại app thì thời gian
  vẫn đúng theo mốc đã lưu nhưng các tiếng tích trong lúc đó bị bỏ lỡ.
- Một số hãng (ColorOS, MIUI…) có tối ưu pin mạnh; nếu buổi tập dài bị dừng ở nền, cho phép
  Bấm Giờ chạy nền trong cài đặt pin.
- Live Update chỉ có trên Android 16+, và người dùng/hãng có thể tắt; khi đó vẫn là thông báo thường.
- Màn hình AOD của ColorOS không hiện thẻ Live Update.
- Đầu thanh phát sáng được bù vị trí theo số đo trên OPPO CPH2873 (ColorOS 17); máy/bản ColorOS
  khác có thể lệch vài pixel (`ProgressArt.TIP_SHIFT_*`).
