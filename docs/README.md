# Nghiên cứu và thử nghiệm

Ghi lại các hướng đã tìm hiểu để đưa chỉ đường của Google Maps lên từng thiết bị: hướng nào dùng được,
hướng nào đã bỏ và vì sao. Cập nhật 25/12/2026, ứng với Band_Navi 0.73. Mã trong kho này đang là bản 0.58,
nên vài phần dưới đây chưa có trong mã.

Cách đọc cột kết quả:

- **Đã thử**: đã chạy trên thiết bị thật.
- **Đọc mã**: kết luận từ mã hoặc tài liệu, chưa chạy thử.
- **Chưa rõ**: chưa có bằng chứng.

Điện thoại dùng để thử: Galaxy Note 8, Android 9, Google Maps 26.40.

## Tóm tắt

| Thiết bị | Đang dùng | Hình, bản đồ thật |
|---|---|---|
| Maimo Watch R | Thẻ chữ qua Maimo Fit | Chưa có cách phù hợp |
| Samsung Galaxy Gear Fit (SM-R350) | Bản đồ vẽ qua CUP | Được, khoảng 0,1–1,3 giây mỗi hình |
| Huawei Band 9 | Thẻ chữ với ◀ ▶ ▲ qua Huawei Health | Mới được bằng tay qua mặt Gallery, khoảng 8 giây mỗi ảnh |
| Huawei Band 7 | Thẻ chữ với ◀ ▶ ▲ qua Huawei Health | Không nhận ảnh trong thông báo |
| Xiaomi Smart Band 10 | Thẻ chữ qua Mi Fitness, chưa thử trên vòng | Có dự án khác làm được bằng app riêng trên vòng |

## Google Maps

| Việc | Kết quả |
|---|---|
| Đọc thông báo dẫn đường | **Đã thử.** Có khoảng cách, tên đường, thời gian còn lại và hình mũi tên. Hướng rẽ phần lớn chỉ nằm trong hình, nên app phải nhận dạng hình. |
| Báo đã tới nơi | **Đã thử.** Thông báo không nói "đã đến". App suy ra khi chặng cuối mất số mét, hoặc khi quá giờ dự kiến mà thông báo đứng yên. |
| Tìm lại đường | **Đã thử.** Maps đổi qua lại vài dòng trạng thái nhiều lần mỗi giây, nên phải lọc trước khi gửi. |
| Không có mạng | **Đã thử.** Chỉ tìm được đường ô tô; xe máy, đi bộ và giao thông công cộng đều đòi mạng. |

Đường đi đầy đủ của Maps không có trong thông báo. Bản đồ trên thiết bị do app tự vẽ từ dữ liệu OpenStreetMap
trên máy: tìm con đường mà Maps nhắc tới, hoặc đi theo đường hiện tại đúng số mét Maps báo.

Tên đường viết tắt ở Hà Nội, đọc được ngày 31/12/2026 (Maps 26.38, Android 13): `P. Chùa Bộc`, `Ng. 1 P. Chùa Bộc`,
`về hướng ...`, `tại ... về hướng ...`. OpenStreetMap ghi đủ "Phố", "Ngõ", nên `Roads.plain` bỏ các chữ này trước khi so.

### Thông báo kiểu mới từ Android 16

**Đã thử trên Android 17, Maps 26.50.** Maps dùng `ProgressStyle`: cả chỉ dẫn nằm trong tiêu đề, dòng thứ hai để trống.
`Turn.parts` và `Turn.trip` đưa nó về dạng cũ.

| Trường | Ví dụ |
|---|---|
| `android.title` | `750 m · Rẽ phải vào P. Xã Đàn/Vành Đai 1`, `100 m · Rẽ trái sau ... (ở bên trái) vào Phố Huế`, `Hướng về Ng. 1 P. Chùa Bộc` |
| `android.subText` | `Đến nơi lúc 12:38`, không còn phút và km còn lại |
| `android.progressMax`, `android.progress` | mét cả chuyến và mét đã đi |

### Máy đóng băng app chạy nền

**Đã thử trên OnePlus, Android 17.** ColorOS đóng băng Band_Navi vài giây sau khi rời màn hình, nên không nghe được Maps dù
quyền đọc thông báo đã bật. Cho phép "Chạy nền khi chỉ đường" trong app rồi khởi động lại Band_Navi thì hết. Xem
trạng thái: `cat /sys/fs/cgroup/apps/uid_<uid>/pid_<pid>/cgroup.freeze` (1 là đang đóng băng).

### Vị trí khi chạy nền

**Đã thử trên Android 13.** `MapService` được bật khi Maps đang ở phía trước. Nếu quyền vị trí chỉ là "Khi dùng app",
Android ghi `Foreground service started from background can not have location` và không đưa vị trí nào. Cần
"Luôn cho phép", bật trong trang cài đặt của app; xin bằng hộp thoại thì Android tự từ chối vì app khai báo cho Android 9.

### Dữ liệu đường Hà Nội

Lấy ngày 31/12/2026 từ [Overpass](https://overpass-api.de), rồi `python3 map/make_roads.py moi.bin roads.bin hn.json`:

```
[out:json][timeout:170];
area["ISO3166-2"="VN-HN"]->.a;
way[highway~"^((motorway|trunk|primary|secondary|tertiary)(_link)?|unclassified|residential|living_street)$"](area.a);
out tags geom;
```

## Maimo Watch R

| Hướng | Kết quả |
|---|---|
| Thẻ thông báo qua Maimo Fit | **Đã thử, đang dùng.** Maimo Fit bỏ qua thông báo cố định và thông báo có thanh tiến trình, nên thông báo của Maps không tự sang được. |
| Biểu tượng riêng cho từng hướng | **Đã thử, không được.** Đồng hồ luôn hiện hình tin nhắn chung. |
| Mũi tên bằng ký tự | **Đã thử.** Chỉ hiện ⬅ ➡ • 👉, cỡ nhỏ. |
| Hiện qua màn hình nghe nhạc | **Đã thử, đã bỏ.** Chữ không to hơn. |
| Phân biệt trái, phải bằng số lần rung | **Đã thử, đã bỏ.** Hai thẻ cách nhau dưới khoảng 5 giây chỉ rung một lần, dễ hiểu nhầm hướng. |
| Ảnh nền mặt đồng hồ | **Đã thử.** Lần đầu 108 giây, sau đó khoảng 17 giây mỗi ảnh, chỉ làm bằng tay trong Maimo Fit. |
| Cài app lên đồng hồ | **Đọc mã.** Không thấy lối cài app trong Maimo Fit. |

## Samsung Galaxy Gear Fit

| Hướng | Kết quả |
|---|---|
| Thẻ thông báo qua Gear Fit Manager | **Đã thử, được.** Hiện đúng biểu tượng app nhưng luôn ở cỡ 63×63. Vòng nhớ biểu tượng theo mã gói, muốn đổi hình phải đổi mã gói. |
| Vẽ bằng thư viện CUP của Samsung | **Đã thử, đang dùng.** Hình 432×128, màn dọc 128×432. |
| Chia màn hình thành nhiều ô để gửi nhanh hơn | **Đã thử, chậm hơn.** Một hình 0,15 giây, 4 ô 0,20, 8 ô 0,29, 16 ô 0,49. |
| Gửi hình liên tục | **Đã thử, không nên.** Vòng từng bị treo rồi hết pin. App gửi từng hình, chờ vòng trả lời, và chỉ vẽ lại khi xe đã đi đủ xa. |
| Giữ màn hình sáng | **Đã thử.** `resume()` không làm sáng màn; hình mới hoặc `showToast()` thì có. Chưa đo pin khi bật cả chuyến. |

Ghi chú khi dùng CUP trên Android 9:

- Khi nối dịch vụ phải chỉ rõ gói `com.samsung.android.wms`.
- Phải bật chế độ màn dọc trước khi kết nối. Nếu không, vòng sẽ mở màn ngang.
- Nút quay lại của vòng che phần dưới của màn dọc, từ khoảng dòng 350.

## Huawei Band 9

| Hướng | Kết quả |
|---|---|
| Thẻ thông báo qua Huawei Health | **Đã thử, đang dùng.** Có rung và tự sáng màn khi bật mục sáng màn trong cài đặt thông báo của vòng. |
| Ký tự mũi tên | **Đã thử.** Hiện được ← → ↑ ◀ ▶ ▲ █ ▄ ▌ ◢ ◣ ◤ ◥; không hiện ⬅ ➡ ⬆ ↩ ↰ ↱ ▀ ▐ ░ và emoji. |
| Mũi tên to, bản đồ ghép từ ký tự | **Đã thử, chỉ để thử nghiệm.** Hiện được nhưng xấu và hơi lệch cột. |
| Ảnh trong thông báo | **Không được.** Nhật ký Huawei Health ghi vòng này không hỗ trợ. |
| Biểu tượng app trong thẻ | **Nhiều khả năng không được.** Vòng hiện hình tin nhắn chung. |
| Wear Engine | **Đọc tài liệu** ([bảng thiết bị](https://developer.huawei.com/consumer/en/doc/connectivity-Guides/service-introduction-0000000000018585), xem lại 31/12/2026). Cần tài khoản nhà phát triển Huawei được duyệt; tài khoản cá nhân có thông tin thiết bị, thông báo và nhắn tin giữa hai app. Nhắn tin cần có app trên vòng, mà chưa thấy cách cài app lên Band. |
| Ảnh qua mặt đồng hồ Gallery | **Đã thử, được.** Khoảng 8 giây mỗi ảnh, phần truyền khoảng 2 giây. Phải làm bằng tay trong Huawei Health, giờ luôn đè lên ảnh. |
| Gửi thẳng mặt đồng hồ qua Bluetooth | **Đang tìm hiểu**, xem mục dưới. |

### Gửi thẳng mặt đồng hồ, theo Gadgetbridge

Ý tưởng: đóng gói mỗi chỉ dẫn thành một mặt đồng hồ có sẵn hình rồi chuyển vòng sang mặt đó, như BandGo làm với
Xiaomi Band 9 Pro. [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) đã có mã gửi, chọn và xóa
mặt đồng hồ cho thiết bị Huawei, nối qua Bluetooth LE.

Đã biết từ mã và tài liệu:

- Band 9 có trong danh sách của Gadgetbridge nhưng mới ở mức thử nghiệm.
- File mặt đồng hồ là một file zip, có `description.xml` và mục `com.huawei.watchface`.
- Muốn giữ dữ liệu đã ghép thì cần ID tài khoản Huawei; nếu không, phải đặt lại vòng.
- Phải chặn Huawei Health trong lúc nối, nên khi đó thẻ chữ không tới vòng.
- Firmware mới có thể từ chối mặt tự làm: theo [thảo luận của Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge/issues/6005),
  Huawei đã đổi cách gửi mặt đồng hồ trên HarmonyOS 6.x và thêm chữ ký do máy chủ của hãng cấp. Lỗi được báo trên
  Watch GT 6 và GT Runner 2. Không tìm cách vượt qua chữ ký này.
- Chưa thấy ai báo đã cài được mặt tự làm trên Band 8 hay Band 9.

Định dạng ảnh bên trong đã rõ (BGRA, nén các dãy cùng màu), nhưng phần bố cục thì chưa. Vì vậy chưa tạo được mặt mới
từ đầu, chỉ thay được ảnh trong một mặt có sẵn mà mình có quyền sửa. Công cụ thử [huawei_face.py](../tools/huawei_face.py) làm việc này, đã
chạy đúng trên máy tính với dữ liệu giả, chưa thử với mặt thật hay trên vòng. Hình bản đồ 194×368 nén còn khoảng 37 KB.

Thứ tự thử: xem phiên bản HarmonyOS của vòng, cài một mặt gốc chưa sửa bằng Gadgetbridge, rồi mới cài mặt đã thay ảnh
và đo thời gian. Nếu mặt gốc cũng không cài được thì dừng hướng này.

Tham khảo về định dạng: [Huawei-hwt-Watchface-Tools](https://github.com/emrahb-ai/Huawei-hwt-Watchface-Tools),
[HuaweiWatchfaceRepacker](https://github.com/NanoGolum/HuaweiWatchfaceRepacker).

Chưa rõ: Band 9 có nhận mặt đồng hồ tự làm không, mỗi lần gửi mất bao lâu, và vòng có rung khi đổi mặt không.

## Huawei Band 7

Dùng câu chữ của Band 9: màn hình cùng cỡ 194×368, cùng qua Huawei Health. Thử ngày 31/12/2026 trên Pixel 4 XL,
Android 13, Huawei Health 17.0.11.300.

| Hướng | Kết quả |
|---|---|
| Thẻ chữ với ◀ | **Đã thử, được.** Hiện đủ mũi tên và chữ. |
| Hình và sơ đồ ghép từ ký tự | **Đã gửi sang vòng, đã bỏ.** Người dùng chọn thẻ chữ cho dễ nhìn; bản đồ chỉ để cho máy hiện được ảnh. |
| Ảnh trong thông báo | **Đã thử, không được.** Huawei Health ghi `device not support notifyPicture`. |
| Thông báo dẫn đường của chính Google Maps | **Đã thử, không sang vòng**, dù mục Google Maps đang bật. Huawei Health ghi `FILTERED because FLAG_NO_CLEAR`: nó bỏ thông báo cố định. |
| Thẻ không sang vòng | Huawei Health ghi `SUB_SWITCH_TURN_OFF` khi Band_Navi chưa bật trong mục Thông báo của vòng. |

## Xiaomi Smart Band

Smart Band 10 nhận cùng thẻ chữ đó qua Mi Fitness. Thử ngày 31/12/2026 trên OnePlus PKG110, Android 17,
Mi Fitness 3.60.0i. Mi Fitness đã nhận thẻ, **chưa thấy thẻ hiện trên vòng**. Những thứ chặn thẻ, theo nhật ký của nó:

| Nhật ký | Cách xử lý |
|---|---|
| `isProgressNotification` | Thẻ có thanh tiến trình, kể cả trống. Có Smart Band 10 thì app không gắn thanh này nữa. |
| `notificationNotEnabled` | Bật Band_Navi trong mục thông báo của vòng. |
| `isNotifyStatusOnScreenLockEnable`, `isKeyguardLocked:false` | Đang đặt chỉ báo khi điện thoại khóa màn hình: tắt đi. |

Máy này không tự hỏi quyền gửi thông báo như Pixel (Android 13), nên app có dòng "Quyền gửi thông báo" khi quyền đang tắt.

### App riêng trên vòng, để hiện bản đồ

**Đã thử, được** (31/12/2026, Mi Fitness 3.60.0i, Android 17): app trong `band/` hiện bản đồ do điện thoại gửi. App viết
bằng Vela JS, nhận dữ liệu qua Mi Fitness bằng SDK `xms-wearable` của Xiaomi. Điện thoại (`BandPicture`, `MiBand`) vẽ cả màn
212×520, nén PNG 64 màu (2–6 KB) rồi gửi từng mẩu; vòng ghép lại, ghi ra file và hiện. Khoảng cách và tốc độ là chữ vòng viết
đè lên ảnh, ở chỗ cố định trong `index.ux`; `BandPicture` phải chừa đúng các chỗ đó. Bản 1.2 để điện thoại gửi kèm vị trí
chữ (`for` và `style` động), nhưng người dùng không thấy rõ số mét nên bỏ.

- `getConnectedNodes` luôn trả về rỗng, nhưng gọi thẳng bằng số của vòng (`did` trong nhật ký Mi Fitness) thì được. Nạp một lần:
  `adb shell am start -n app.maimonav/.MainActivity --es node <số>`.
- Tin gửi trước khi trang trên vòng mở xong bị mất, nên app chờ 1,5 giây sau khi mở.
- Cài đè app trên vòng thì bản cũ có thể vẫn chạy, và ghi ảnh mới vào tên file cũ thì vòng có thể hiện lại ảnh cũ. Đã xử lý bằng
  hai việc cùng lúc (xóa hẳn app rồi cài lại, mỗi ảnh một tên mới), nên chưa biết cái nào là nguyên nhân. Màn hình chờ ghi số
  phiên bản để biết bản nào đang chạy.
- Bản 1.0 trên vòng gửi tin ngược về điện thoại mà Mi Fitness không chuyển. App không dựa vào các tin này.
- Biển tốc độ lấy từ OpenStreetMap: ở Hà Nội khoảng một nửa đường lớn có. Camera phạt nguội cả thành phố chỉ có 1 điểm, nên
  không vẽ. Không có nhà, công viên vì `roads.bin` chỉ chứa đường.

Cài app lên vòng: bật Gadgetbridge với khóa lấy từ log Mi Fitness (Hồ sơ › Giới thiệu ứng dụng này › chạm logo 10 lần). Trước đó
phải tắt quyền "Thiết bị ở gần" của Mi Fitness, vì dừng nó thì chưa tới một giây sau nó tự chạy lại và giữ vòng. Mở `band.rpk`
bằng Gadgetbridge, cài xong thì tắt Gadgetbridge và bật lại quyền đó.

- **Đọc mã Mi Fitness 3.60.0i** (31/12/2026): cổng `XMS_WEARABLE_SERVICE` có ở bản quốc tế. Nó đòi app trên vòng
  [cùng mã gói và khóa ký](https://iot.mi.com/vela/quickapp/en/features/network/interconnect.html) với app Android, và quyền do
  người dùng cấp. Trong lớp xử lý cổng này không thấy danh sách duyệt của Xiaomi, khác với điều
  [MiWearBridge](https://github.com/batareya16/MiWearBridge) nói.
- Phải cài app lên vòng trước, nếu không Mi Fitness trả lời `app not installed`. Mi Fitness không có chỗ cài app ngoài, nên
  cần khóa của vòng và một công cụ khác (Gadgetbridge, AstroBox).
- Smart Band 10 chạy được app ngoài, không bị khởi động lại.

### Học từ G Navigation

Mẫu giao diện là [G Navigation](https://gnavigation.men) (Gnavi), chỉ học ý tưởng.

- **Màn rẽ**: còn 100 m tới chỗ rẽ thì bỏ bản đồ, chỉ còn một mũi tên và số mét rất to (`Turn.close`).
- **Quá tốc độ**: vượt giới hạn từ 5 km/h trong 3 lần đo liền thì vòng chuyển đỏ và rung hai nhịp ngắn, tới khi về dưới giới hạn
  (`Turn.tooFast`). Công tắc "Rung khi quá tốc độ" chỉ tắt rung. Đường không có số liệu giới hạn thì không báo.

### Chuyến thử với vị trí giả lập

Ngày 31/12/2026, OnePlus, Android 17: hai chuyến 1,8 km Quang Trung – Tràng Thi, Google Maps dẫn đường thật trên vị trí giả. Đạt: màn rẽ
bật ở 100 m, Maps tính lại đường khi đi lố thì vòng đổi theo, báo quá tốc độ (72 ở đường 60), 45 lần gửi ảnh không hỏng lần nào.

- Google Maps báo mét theo nấc 50 m khi còn trên 300 m, nấc 10 m khi gần, và im lặng khoảng 40 m cuối. App tự đếm tiếp bằng GPS (`Turn.left`).
- Nguồn vị trí `fused` mặc định là mức tiết kiệm pin; phải xin `QUALITY_HIGH_ACCURACY`.
- Trong phố cổ gần như ngã tư nào cũng có camera, nên chỉ báo từ 150 m.
- **Vòng tự khởi động lại** (khoảng 8–12 giây) ba lần, sau khoảng 125, 188 và 152 ảnh cộng dồn, ở cả nhịp 1 giây và 2 giây.
  Vậy có vẻ do tổng số ảnh, không do tốc độ, và thoát app trên vòng không xóa số đã cộng; nghi vòng không trả lại bộ nhớ của ảnh cũ. Chưa chứng minh. Kiểu "Chỉ dẫn" chỉ gửi vài ảnh mỗi ngã rẽ. Đã thử ở app 1.5 mà không đỡ:
  `global.runGC()` sau mỗi ảnh ([tài liệu Vela](https://iot.mi.com/vela/quickapp/zh/guide/best-practice/memory.html)), bỏ tin `ok`, xóa ảnh cũ
  ngay khi ảnh mới hiện. Tài liệu Vela không có `canvas`. Từ app 1.6 ảnh đứng yên, vòng chỉ dời
  mũi tên mỗi giây: cùng chuyến 1,8 km tốn 22 ảnh thay vì 129, không rớt. Ngưỡng vẫn còn đó, chỉ lâu tới hơn.
- Vòng vừa khởi động lại thì Gadgetbridge tự chạy và giành kết nối của Mi Fitness, bản đồ không về được: chỉ để Gadgetbridge khi cần cài app.
- Vòng chỉ rung ở 200 m, 50 m và khi tới nơi (`Buzzer`), vì lúc đi lố Maps đổi chỉ dẫn 5–6 lần trong 10 giây.
- Sau khi cài bản mới, ColorOS có lúc không nối `MapsListener` dù quyền vẫn bật: app không nhận gì từ Maps. `MapsListener.reconnect` nối lại khi mở app.
- Muốn giả lập trên máy này: app giả lập phải được chọn trong Tùy chọn nhà phát triển và được phép chạy nền, nếu không máy đóng băng nó.

### Camera phạt nguội

Chỉ có Hà Nội. Tên lấy từ danh sách Công an Hà Nội công bố ngày 1/4/2026, tọa độ từ
[vn-road-data](https://github.com/vungoduyhd/vn-road-data) (commit `72f11ab`, README ghi ODbL 1.0 nhưng kho không có file giấy phép).
`app/assets-main/assets/cameras.txt` là dữ liệu phái sinh, theo cùng giấy phép.

Đối chiếu ngày 31/12/2026:

| Việc | Kết quả |
|---|---|
| So tên với 14 [ảnh danh sách gốc](https://baovanhoa.vn/doi-song/ha-noi-vi-tri-lap-dat-1837-camera-ai-giam-sat-an-ninh-trat-tu-216307.html), đọc bằng mắt | Khớp, không có dòng thừa. Đợt 1 có 187/195 dòng được gắn tọa độ, đợt 2 chỉ có một phần |
| Đường trong tên có đi qua điểm đó không (dưới 60 m, theo OpenStreetMap) | 283 điểm đúng cả hai đường, 70 điểm đúng một đường, 65 điểm không kiểm tra được |
| Đưa vào app | 353 điểm; bỏ 65 điểm kia, trong đó có Ngã tư Sở và Ngã tư Cầu Giấy |

Chưa ai kiểm tra camera có thật ở từng chỗ. Đợt 2 được công bố là "dự kiến đưa vào sử dụng trong tháng 7/2026". Danh sách không ghi
camera nào đo tốc độ. Vì vậy app chỉ hiện một biểu tượng khi có điểm trong 150 m phía trước, trên đúng hướng đi (`Cameras.ahead`), không
rung và không ghi số mét. Tắt "Báo camera phạt nguội" thì app không tra cứu nữa.

Nguồn khác đã xem: BandGo (cùng danh sách, AGPL-3.0, không có tọa độ), OpenStreetMap (1 điểm ở Hà Nội), SCDB (cấm chuyển dữ liệu cho
bên khác), Vietmap, TomTom, HERE (thương mại, không rõ điều khoản).

Hai dự án tham khảo:

- [BandGo](https://github.com/BaoHien1504/BandGo) (AGPL-3.0): gửi mỗi chỉ dẫn thành một mặt đồng hồ viết bằng Lua.
  Tác giả đã thử trên Smart Band 9 Pro bản quốc tế; Band 8 Pro và 10 Pro chưa thử; Band 8, 9, 10 thường và
  Band 7 Pro không hỗ trợ. Cần khóa band lấy từ nhật ký Mi Fitness.
- [WristNav](https://minhngoc2512.github.io/bandnav) (trước là BandNav): chỉ cho Smart Band 10, cài app riêng lên band.
  Mã của app không được công bố.

## Thông tin cần giữ kín

Khóa band, ID tài khoản Huawei và file nhật ký của Mi Fitness hay Huawei Health là dữ liệu riêng.
Đừng gửi cho ai và đừng đưa lên kho này, kể cả khi báo lỗi.

## Giấy phép

Mã trong kho này không chép từ BandGo hay Gadgetbridge. Cả hai dùng AGPL-3.0: nếu sau này dùng mã của họ,
bản phát hành phải theo giấy phép đó và ghi nguồn.
