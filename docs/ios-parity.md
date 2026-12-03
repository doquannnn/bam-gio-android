# Đối chiếu bản iOS ↔ Android

Nguồn iOS: [`doquannnn/bam-gio-ios`](https://github.com/doquannnn/bam-gio-ios), nhánh `main`
(clone ngày 03/12/2026). Khi iOS đổi hành vi, thêm dòng mới trỏ tới commit iOS tương ứng.

| Phần | Nguồn iOS | Android | Trạng thái |
| --- | --- | --- | --- |
| Lịch pha, phiên theo mốc thời gian, pause/resume/skip, tiếng tích 3-2-1, chuỗi mô tả | `Shared/Workout.swift`, `Tests/main.swift` | `model/Workout.kt`, `WorkoutTest.kt` (port toàn bộ kịch bản test) | Unit test đạt |
| Store, lưu cài đặt/phiên, kết thúc lưu/không lưu | `BamGio/WorkoutStore.swift` | `data/WorkoutStore.kt` | Test tích hợp trên máy đạt |
| Lưu buổi tập (chỉ quyền ghi) | `BamGio/HealthWorkout.swift` (HealthKit) | `data/HealthConnectWriter.kt` (Health Connect) | Ghi + xoá thử trên máy đạt |
| Tiếng tích trộn với nhạc | `BamGio/CountdownAudio.swift` | `service/TickPlayer.kt` | Chạy trên máy; âm thanh chưa được nghe xác nhận bằng tai |
| Live Activity / Dynamic Island | `BamGioActivity/` | `service/WorkoutService.kt` (Live Update) | Kiểm tra trên máy: chip, màn khoá, đổi pha ở nền |
| Màn Cài đặt, Đang tập, Hoàn thành | `BamGio/Screens/` | `ui/screens/` | Kiểm tra trên máy |
| Design system | Fitness + Liquid Glass (chỉ tối) | Google Health / GM3 (sáng + tối) | Thay có chủ đích theo yêu cầu |
