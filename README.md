# Trợ lý Hay Day cho Android

Ứng dụng Android không cần root, dùng AccessibilityService để thao tác và MediaProjection để nhận ảnh màn hình. OpenCV so khớp mẫu ảnh; ứng dụng không đọc hay sửa dữ liệu nội bộ của trò chơi.

## Tác vụ

- **Cây trồng, vật nuôi, nhà máy, đơn hàng:** thu hoạch, cho ăn, thu sản phẩm, xếp hàng sản xuất, giao đơn xe tải và bổ sung cửa hàng.
- **Tính năng mới v1.70–v1.74:** có công tắc cho Câu cá/bãi trai, Điểm đến thuyền, Khu bảo tồn, Thành thạo máy, Farm Together, Farm Pass, Thung lũng/sự kiện. Các tác vụ này chạy theo chuỗi mẫu ảnh tùy chọn do người dùng tự cấu hình; chúng tắt mặc định và không có hành động nào được định sẵn. Nếu chưa cấu hình chuỗi, ứng dụng sẽ ghi nhật ký và bỏ qua.

Chuỗi mẫu không hiểu ngữ cảnh hoặc tự chọn phần thưởng. Hãy chỉ thêm mẫu cho thao tác bạn muốn cho phép; chuỗi sẽ dừng ngay khi không tìm thấy mẫu ở bước hiện tại. Các màn hình, vật phẩm và bố cục có thể thay đổi theo phiên bản game, kích thước màn hình và tài khoản.

## Cấu hình mẫu cho tính năng mới

Trong `BotConfig.kt`, thêm tên mẫu theo đúng thứ tự thao tác vào `featureTemplateSteps`. Ví dụ minh họa:

```kotlin
val featureTemplateSteps: Map<String, List<String>> = mapOf(
    "fishing" to listOf("fish_collect", "mussel_collect"),
    "boat" to listOf("boat_open", "boat_destination"),
)
```

Mỗi ảnh PNG đặt trong thư mục tương ứng:

```text
/sdcard/Android/data/com.haydaybot/files/templates/<category>/<template>.png
```

Ví dụ: `.../templates/fishing/fish_collect.png`. Có thể dùng mẫu trong `assets/templates/` thay cho thư mục trên. Hãy cắt ảnh nhỏ, rõ nét từ chính thiết bị sẽ chạy bot; các mẫu sai có thể khiến ứng dụng bấm nhầm.

## Biên dịch

Yêu cầu Android Studio, JDK 17 và Android SDK 34.

1. Mở thư mục dự án trong Android Studio và chờ Gradle đồng bộ.
2. Chạy `./gradlew assembleDebug` hoặc chọn **Build > Build APK(s)**.
3. APK debug nằm tại `app/build/outputs/apk/debug/app-debug.apk`.

## Thiết lập và sử dụng

1. Mở ứng dụng, cấp quyền Trợ năng và quyền chụp màn hình khi được yêu cầu.
2. Mở Hay Day, quay lại ứng dụng và chọn tác vụ muốn bật.
3. Chỉ bật các tác vụ mới sau khi đã cấu hình đúng chuỗi mẫu.
4. Nhấn **Bắt đầu**; dùng thông báo hoặc nút trong ứng dụng để dừng.

## Tinh chỉnh

Các danh sách cây trồng, máy sản xuất, nhịp chạy và độ trễ nằm trong `BotConfig.kt`. Ứng dụng lấy tối đa một ảnh màn hình mỗi 400 ms và tái sử dụng ma trận OpenCV cho cùng một khung hình để giảm cấp phát bộ nhớ và chuyển đổi ảnh lặp lại.

> Việc sử dụng bot có thể vi phạm Điều khoản dịch vụ của Supercell. Tự chịu trách nhiệm khi sử dụng.
