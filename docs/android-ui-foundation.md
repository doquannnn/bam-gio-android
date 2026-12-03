# Nền tảng giao diện Android BamGio

Ngày lập: **03/12/2026**. Compose BOM 2026.12.00, Material 3 1.5.0, compileSdk 37.2.

## Nguồn: Google Health

App **Google Health** (`com.fitbit.FitbitMobile` 5.13.1) trên OPPO CPH2873 (Android 17), đọc
qua ADB ở cả chế độ sáng và tối (ảnh trong `docs/design-reference/`). Màu đo trực tiếp từ ảnh
chụp màn hình; khớp bảng màu Google Material 3 (GM3):

| Vai trò | Sáng | Tối | Thấy ở Google Health |
| --- | --- | --- | --- |
| Nền màn hình (`surface`) | `#FFFFFF` | `#131314` | Nền trang danh sách |
| Thẻ/hàng (`surfaceContainer`) | `#F0F4F9` | `#1E1F20` | Thẻ "Chỉ số chính", hàng danh sách, nền trang Hôm nay |
| `surfaceContainerHighest` | `#DDE3EA` | `#333537` | Nút bút chì, thẻ "Chỉ số sẵn sàng" |
| `primary` | `#0B57D0` | `#A8C7FA` | Huy hiệu 0/3, chữ liên kết |
| `secondaryContainer` | `#C2E7FF` | `#004A77` | Nút "Ghi lại"/"Bắt đầu", chip "Chỉnh sửa", chỉ báo tab |
| `onSurfaceVariant` | `#444746` | `#C4C7C5` | Chữ phụ |

Đặc điểm lấy sang:

- Nền phẳng, **không bóng đổ, không gradient**. Chiều sâu bằng tông nền (surface → container).
- **Thẻ màu nhạt bo 28** với **cột biểu tượng lõm** bên trái (thẻ Số bước/Giấc ngủ/Cardio):
  `BamMetricTile`.
- **Danh sách phân đoạn**: hàng cách nhau 2dp, hàng đầu/cuối bo 24 phía ngoài, bo 4 phía trong
  (trang "Tìm bài tập thể dục"): `BamGroup`.
- Nút viên thuốc cao, tông `secondaryContainer`; nút tròn biểu tượng tông `secondaryContainer`.
- Chữ **Google Sans Flex** (OFL, nhúng ở `res/font`); số liệu bật trục `ROND` = 100 cho mặt
  số tròn (thay SF Pro Rounded của iOS), `tnum` để số không nhảy.

## Màu pha

Theo các thẻ màu của Google Health; mỗi pha có `container`, `onContainer`, `inset`, `accent`
(`BamPhaseColors`, sáng/tối riêng):

| Pha | Gốc Google Health | container sáng / tối | accent sáng / tối |
| --- | --- | --- | --- |
| Get Ready | (cam, cùng công thức) | `#FFDCBE` / `#6B3A00` | `#C05A00` / `#FFB77C` |
| Work | Thẻ Cardio (xanh dương) | `#D0E4FF` / `#04409F` | `#0B57D0` / `#A8C7FA` |
| Rest Between Sets | Thẻ Số bước (xanh ngọc) | `#90F4EA` / `#00504B` | `#007A70` / `#4FDBCC` |
| Rest Between Reps | Thẻ Giấc ngủ (tím) | `#EDDCFF` / `#5A2F90` | `#7B4BC2` / `#D4BBFF` |

`accent` dùng cho vòng tiến độ, khúc timeline, chấm chú giải, số đếm ngược và khúc thanh tiến độ
trong thông báo; `container` là rãnh vòng và nền badge. Màu luôn đi kèm chữ (badge, chú giải).

## Quy tắc

- Token chỉ khai báo trong `ui/theme/` (`BamTheme.kt`, `BamType.kt`). Composable không viết hex,
  cỡ chữ hay bo góc rời; thiếu thì thêm token trước.
- Màn hình (`ui/screens/`) nhận giá trị + callback, không đọc `WorkoutStore`. `BamGioRoot` nối store.
- Component mới thêm vào `BamComponents.kt`; mỗi màn có `@Preview` sáng, tối, 320dp và cỡ chữ 2x.
- Vùng chạm ≥ 48dp. Nút chỉ có biểu tượng phải có `contentDescription`.
- Cỡ chữ hệ thống ≥ 1.5: hàng xếp dọc, vòng tiến độ đổi thành thẻ viền màu pha, hai thẻ số liệu
  xếp dọc. Số liệu tự co chữ (`TextAutoSize`) thay vì bị cắt.
- Hàng nhãn/điều khiển xếp dọc khi hẹp hơn 260dp (iOS dùng 300pt; Android phổ biến rộng ~360dp).
- TalkBack: chỉ vùng badge pha là live region (đọc khi đổi pha/tạm dừng), không đọc từng giây.
- Chuyển động: đổi màu pha 180ms; nút chính đổi hình tròn ↔ vuông bo 28 (Material 3 Expressive)
  khi tạm dừng/tiếp tục; chuyển Cài đặt ↔ Đang tập bằng fade + scale.
- Chế độ sáng/tối theo hệ thống (`isSystemInDarkTheme`), cửa sổ khởi động dùng
  `values-night` để không nháy trắng.

## Đã kiểm tra trên máy thật (OPPO CPH2873, Android 17, 1256×2760, 560dpi, cỡ chữ 1.15)

Màn Cài đặt (sáng), Đang tập (sáng/tối), hộp Kết thúc, cảnh báo thông báo tắt kèm nút Turn on,
Live Update trên thanh trạng thái và màn hình khoá. Chưa kiểm tra bằng mắt: TalkBack, cỡ chữ
2x trên máy, màn 320dp (chỉ có Preview).
