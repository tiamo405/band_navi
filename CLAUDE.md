# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Band_Navi là app Android (Java thuần, không Gradle, không AndroidX) đọc thông báo dẫn đường của Google Maps rồi gửi
hướng rẽ, khoảng cách, tên đường lên Maimo Watch R, Samsung Gear Fit, Huawei Band 9, Band 7 và Xiaomi Smart Band 10. Tài liệu và chữ trên giao diện
viết bằng tiếng Việt; tên và comment trong code viết bằng tiếng Anh.

## Lệnh

### Build APK

Linux: `./app/build.sh` build riêng `main.apk` trong Docker (image `band-navi-build`, SDK không nằm trên máy). Script lấy
số phiên bản, quyền và thân manifest của app chính từ `build.ps1`, nên chỉ sửa ở `build.ps1`; icon thì phải sửa cả
`app/docker/Icon.java`. Các gói mũi tên cho Watch R và Gear Fit vẫn chỉ build được trên Windows PowerShell:

`app\build.ps1` build mọi APK vào `app\out`. JDK 17, build-tools 34, platform 34, adb (trong `tools\`) và
`app\libs\cup-v1.0.0.jar` không nằm trong git; đường dẫn chính xác và nguồn tải ở `README.md`.
Script tự tạo `app\debug.keystore` nếu chưa có. Không được xóa hay tạo lại khóa này: bản cập nhật phải ký cùng khóa.

Số phiên bản là `$version` trong `app/build.ps1` (58 → `0.58`).

### Kiểm thử (chạy được trên Linux, chỉ cần JDK)

Test là các class có `main`, không dùng JUnit. `Turn`, `Roads`, `StripMap`, `Png`, `Cameras`, `Buzzer`, `Frame` không import Android nên biên dịch riêng được:

```bash
mkdir -p app/out/test
javac -encoding UTF-8 -d app/out/test app/src/app/maimonav/{Turn,Roads,StripMap,Png,Cameras,Buzzer,Frame}.java app/test/app/maimonav/*.java
```

Chạy từng test từ thư mục gốc của kho:

```bash
java -cp app/out/test app.maimonav.KeepTest app/test/keep.txt
java -cp app/out/test app.maimonav.LinesTest
java -cp app/out/test app.maimonav.PngTest
java -cp app/out/test app.maimonav.BuzzerTest
java -cp app/out/test app.maimonav.FrameTest
java -cp app/out/test app.maimonav.CamerasTest app/assets-main/assets/cameras.txt
node band/test.mjs                         # app trên vòng: ghép ảnh, số và mũi tên
java -cp app/out/test app.maimonav.RoadsTest app/assets-main/assets/roads.bin
java -cp app/out/test app.maimonav.StripTest app/assets-main/assets/roads.bin
java -cp app/out/test app.maimonav.TurnTest app/out/work   # cần icon do build.ps1 tạo ra
```

`KeepTest` khóa câu chữ của Watch R và Gear Fit để thêm thiết bị khác không làm chúng đổi. Chỉ khi cố ý đổi câu chữ mới
ghi lại `keep.txt`, bằng cách thêm tham số `write` vào cuối lệnh.

### Công cụ Python

```bash
python3 tools/huawei_face.py test                               # tự kiểm tra, không cần file ngoài
python3 map/make_roads.py roads.bin Saigon.osm.pbf baria.json   # tạo dữ liệu đường từ OpenStreetMap
python3 map/make_roads.py moi.bin roads.bin hn.json             # ghép thêm một vùng vào file đã có
```

`make_roads.py` ghi và `Roads.java` đọc cùng một định dạng nhị phân (mô tả ở đầu `make_roads.py`): đổi thì phải đổi cả hai.

### Thử trên điện thoại

`. tools\phone.ps1` nạp `Show-PhoneUi` và `Save-PhoneShot` (qua adb). `MainActivity` nhận các extra khi chạy bằng
`am start`: `test` (cả dạng `left|150 m|Phố Huế|7 phút · 2,4 km · Dự kiến 10:24`, `left`, `right`, `straight`, `uturn`, `arrived`, `near`, `card`, `blocks`, `glyphs`, `close`),
`at` (vị trí giả `lat,lon,bearing` hoặc thêm `,km/h`, lat/lon là số nguyên 1e-6 độ), `capture` (boolean, chụp màn hình vòng Gear Fit).
Nhật ký và hình đã gửi nằm trong thư mục external files của app (`journal/`, `last.png`, `band.png`).

## Kiến trúc

### Một mã nguồn, 11 APK

Mọi APK chứa cùng một `classes.dex`; chỉ khác manifest, nhãn và icon, đều sinh ra trong `build.ps1` (không có file
`AndroidManifest.xml` trong kho). `main` là app thật. Các gói `app.maimonav.<hướng>` (Watch R) và `app.gearnav2.<hướng>`
(Gear Fit) chỉ để đăng thông báo, vì app của hãng hiện icon của gói đăng nó.
`Poster.postVia` gửi broadcast tới `PostReceiver` trong gói con, chặn bằng permission mức signature.

Gear Fit nhớ icon theo mã gói: muốn đổi hình phải đổi mã gói, ở cả `build.ps1` và `Watch.java`.

### Luồng dữ liệu

1. `MapsListener` đọc thông báo Maps. Hướng lấy từ chữ (`Turn.fromText`), không có thì nhận dạng hình mũi tên
   (`Turn.fromIcon`). Chỉ gửi khi đổi chỉ dẫn hoặc qua mốc 1000/200/50 m, vì mỗi thẻ làm thiết bị rung.
2. `Cards` là trung tâm điều phối: nhớ thẻ cuối, chọn thiết bị nhận (`Watch.receivers`) và định dạng riêng cho từng thiết bị.
3. Đầu ra:
   - Thẻ chữ: `Poster`. Các vòng có `Watch.packages == null` (Band 9, Band 7, Smart Band 10) nhận chung một thẻ do chính
     app `main` đăng, kèm thanh tiến trình trống để Maimo Fit bỏ qua (không gắn khi có Smart Band 10, vì Mi Fitness lọc nó). Không tách thành nhiều thẻ: Huawei Health và
     Mi Fitness chép mọi thẻ của `main`, vòng sẽ rung nhiều lần. Band 9 phải đứng trước trong `Watch` vì thẻ của nó có thể là hình vẽ.
   - Hình trên Gear Fit: `Drawing` dùng thư viện CUP của Samsung (có reflection và bọc `Context` để chạy trên
     Android 9). Gửi từng hình một và chờ vòng trả lời; lỗi thì quay về thẻ chữ.
   - Bản đồ: `MapService` lấy GPS, `Roads` tìm đường tới ngã rẽ, `MapPicture` vẽ cho Gear Fit, `StripMap` ghép ký tự cho Band 9.
   - Smart Band 10, kiểu "Bản đồ" và "Chỉ dẫn" (`mi_plain`: chỉ màn mũi tên, không vẽ bản đồ): `MiBand` gửi ảnh cả màn hình (`BandPicture`, nén bằng `Png`) ; ảnh đứng yên, khoảng cách, tốc độ, camera và mũi tên vị trí (`Frame`, hình từ `band/Pictures.java`) vòng tự đặt đè lên mỗi giây, vị trí ghi ở cả `BandPicture` và `index.ux`. Chỉ gửi ảnh mới khi thật cần (`Cards.follow`): khoảng 150 ảnh thì vòng tự khởi động lại cho app trong `band/` qua SDK của Xiaomi
     và Mi Fitness; hỏng ở bước nào thì quay về thẻ chữ. App trên vòng phải cùng mã gói và khóa ký với app `main`, và các
     loại tin (`nav`, `img`, `end`, `hi`, `bad`, `bye`) phải khớp giữa `MiBand.java` và `band/src/pages/index/index.ux`.

`Turn` chứa toàn bộ câu chữ và logic thuần. `Preview` dùng đúng các hàm đó để hình xem trước khớp với thẻ thật.

### Ràng buộc cần giữ

- `Turn`, `Roads`, `StripMap`, `Png`, `Cameras`, `Buzzer`, `Frame` không được import class Android, nếu không test trên máy tính sẽ hỏng.
- Không đoán: không nhận ra hướng thì trả `Turn.UNKNOWN` ("Xem bản đồ"), không tìm được đường thì không vẽ bản đồ.
- Đọc và vẽ bản đồ chạy trên executor `MAPS` của `Cards`; kết quả bị bỏ nếu `count` đã đổi (đã có thẻ mới hơn).
- Tọa độ là số nguyên 1e-6 độ ở mọi nơi.
- Các hằng số về độ rộng chữ, ký tự hiện được và thời gian chờ đo từ thiết bị thật, đừng "dọn" chúng.
- Nhật ký chứa vị trí của người dùng: chỉ lưu trên điện thoại, không gửi đi đâu.

`docs/README.md` ghi các hướng đã thử và đã bỏ trên từng thiết bị; đọc trước khi đề xuất cách hiển thị mới. File đó ứng
với bản 0.73, còn mã trong kho là 0.58, nên có phần mô tả chưa có trong mã.

`.gitignore` bỏ qua `tools/*` trừ `phone.ps1`: file mới trong `tools/` phải `git add -f`.
