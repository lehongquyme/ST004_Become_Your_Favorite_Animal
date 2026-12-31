# ST004 – Become Your Favorite Animal

App Android (Jetpack Compose + Hilt), khung giống ST002: Splash → Ngôn ngữ → Intro → Quyền → Home, quảng cáo Adsmod, Firebase.

## Tính năng
- **Bạn là con gì? (Quiz)**: 8 câu hỏi tính cách → ra 1 trong 12 con vật (`model/Quiz.kt`, `model/Models.kt`).
- **Selfie hoá thú**: chụp/chọn ảnh, ML Kit tìm khuôn mặt ngay trên máy (ảnh không gửi đi đâu), tự đeo tai/mũi/ria con vật; kéo, chụm để phóng to, xoay 2 ngón; thêm sticker; lưu vào app + thư viện ảnh (Pictures/BecomeAnimal), chia sẻ.
- **Các con vật**: 12 tính cách, bấm vào để hoá thân.
- **Ảnh của tôi**: xem / chia sẻ / xoá ảnh đã lưu.
- **Bộ sưu tập**: lưu ảnh hoá thành con mới thì con đó được sưu tập và mở khoá thêm 1 sticker (8 sticker miễn phí + 12 mở khoá).
- **Cổng phụ huynh**: hỏi một phép nhân trước khi mở link ra ngoài app (đánh giá, chia sẻ app, chính sách).
- Ngôn ngữ: English (mặc định), Tiếng Việt.

## Trước khi phát hành
1. Tạo Firebase app cho package `com.tqascend.becomeanimal.app` rồi đặt `app/google-services.json` (có file thì plugin Firebase tự bật).
2. Thay ID test trong `app/src/main/res/values/ads_id.xml` bằng ID AdMob thật.
3. Thay `Config.PRIVACY_URL` trong `model/Models.kt`.
4. Tạo `keystore.properties` từ `keystore.properties.example`.
5. Nếu nhắm trẻ em (Mỹ: COPPA, Canada): đăng ký Google Play Families, đánh dấu quảng cáo là child-directed và chỉ giữ các mạng quảng cáo đã được chứng nhận Families.

## Build
./gradlew :app:assembleDebug
