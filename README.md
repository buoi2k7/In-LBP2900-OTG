<div align="center">

<img src="res/drawable-nodpi/icon.png" alt="In LBP2900 Icon" width="110">

# In LBP2900 • 1.3

In từ điện thoại Android ra **Canon LBP2900** qua cáp USB OTG.  
Không cần máy tính, không cần quyền Internet.

![Android](https://img.shields.io/badge/Android-10%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![ARM64](https://img.shields.io/badge/ABI-ARM64-blue?style=flat-square)
![License](https://img.shields.io/badge/License-GPLv3-orange?style=flat-square)
![Printer](https://img.shields.io/badge/Printer-Canon%20LBP2900-critical?style=flat-square)

</div>

## Chức năng
- In PDF, ảnh, Word, Excel, PowerPoint, ODT, RTF, TXT (xử lý trực tiếp trên máy)
- In 2 mặt thủ công (in mặt trước, hướng dẫn đảo giấy rồi in mặt sau)
- Xem trước, phóng to, chỉnh lề, xoay, co giãn và căn vị trí trang
- Chọn trang, số bản, chế độ chữ/ảnh và độ đậm
- In trực tiếp từ ứng dụng khác qua In hệ thống của Android

## Hỗ trợ
- **Điện thoại:** Android 10 trở lên, ARM64, có hỗ trợ USB OTG
- **Máy in:** Canon LBP2900 (USB `04A9:2676`)
- **Khổ giấy:** A4, A5, B5 (JIS), Letter, Legal (600 dpi)

## Lưu ý
- Bố cục tệp Office có thể khác Microsoft Office. Không hỗ trợ tệp có mật khẩu.
- Tính năng in 2 mặt và in hệ thống nên in thử trên giấy trắng trước khi dùng chính thức.
- Mới thử nghiệm trên Redmi Note 13 Pro 4G; các máy khác có đủ Android 10+, ARM64 và USB OTG cần tự kiểm tra thêm.
- Dự án độc lập, không liên quan đến Canon. Không bảo hành.

## Xây dựng từ mã nguồn
Cần Windows, PowerShell 7, Python 3.10+, JDK 17 và Android SDK (`platforms/android-36`, `build-tools/36.0.0`, NDK `28.2.13676358`).

```powershell
pwsh -File ./test.ps1
pwsh -File ./build.ps1
```

APK xuất ra tại `build/out/InLBP2900-1.3.apk` (dùng `-Emulator` để build cho `x86_64`). Khóa ký nằm tại `build/keys/` và **không** được đưa lên kho mã nguồn này.

## ☕ Ủng hộ
<p align="center">
  <img src="docs/momo.jpg" alt="Mã QR MoMo" width="280">
</p>

## Giấy phép và ghi công
Phần ứng dụng theo **GPLv3**, xem [LICENSE](LICENSE). Các thư viện và phông chữ đi kèm giữ giấy phép riêng.
- [ohmycapT](https://github.com/tereyagburak/ohmycapT) và Hi-SCoA © Alexey Galakhov
- [capt-usb-print](https://github.com/alcovaibe/capt-usb-print) (CAPT, LibreOfficeKit; [mã nguồn tương ứng v0.1.3+build.370](https://github.com/alcovaibe/capt-usb-print/releases/tag/v0.1.3%2Bbuild.370))
- [captdriver](https://github.com/ValdikSS/captdriver), [ESP32s3 AirPrint](https://github.com/marion001/ESP32s3_N16R8-AirPrint)
- [LibreOffice](https://github.com/LibreOffice/core) (MPL 2.0)
