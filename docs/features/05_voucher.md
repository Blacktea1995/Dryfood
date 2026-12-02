# Chức năng 5 — Voucher đề xuất theo hạng tài khoản

## Mục tiêu

Gợi ý mã giảm giá cho giỏ hàng hiện tại, chia hai nhóm:

- **Dành riêng cho bạn** — mã theo hạng của tài khoản (khách mới / khách cũ / VIP).
- **Khuyến mãi chung** — mã ai cũng dùng được.

Kèm theo: nhập tay một mã để kiểm tra, hoặc chọn từ danh sách gợi ý.

## Phân hạng tài khoản

Backend tự tính, **không tin client**. Ba hạng:

| Hạng | Điều kiện |
|---|---|
| Khách mới (`NEW`) | chưa có đơn **hoàn tất** nào |
| Khách cũ (`RETURNING`) | từ 1 đơn hoàn tất trở lên |
| VIP (`VIP`) | đạt ngưỡng chi tiêu **hoặc** số đơn trong khoảng thời gian cấu hình |

Quy tắc quan trọng:

- **Chỉ tính đơn `DELIVERED`.** Đơn `CANCELLED`, `PENDING`, `CONFIRMED`, `SHIPPING` không được tính. Có test riêng chứng minh điều này (`cancelledOrdersExcluded`, `shippingNotCounted`, `cancelledDoesNotPushSpendingOverThreshold`).
- **VIP bao gồm quyền lợi của khách cũ**: mã `RETURNING` dùng được cho VIP. Chiều ngược lại không đúng.
- **Tính lại mỗi lần hỏi**, không lưu sẵn vào bảng khách hàng — tránh lệch khi đơn đổi trạng thái.
- Không tái sử dụng phân khúc RFM: module `service/analytics/RFM.java` chỉ gom cụm để phân tích, không trả về hạng cho từng khách, nên tính trực tiếp từ đơn hoàn tất.

Cấu hình (`application.properties`, đọc lại được bằng biến môi trường):

```
tier.vip.min-total-spent=2000000
tier.vip.min-orders=5
tier.vip.window-days=365
```

Đặt cả hai ngưỡng `<= 0` để **tắt hẳn** việc xét VIP.

## Mô hình dữ liệu

`Voucher` được mở rộng (giữ nguyên mọi trường cũ, chỉ thêm):

| Trường | Ý nghĩa |
|---|---|
| `name` | tên hiển thị; để trống thì dùng `code` |
| `audience` | `ALL` / `NEW` / `RETURNING` / `VIP`, mặc định `ALL` |
| `usageLimitPerUser` | số lượt tối đa mỗi người, null = không giới hạn |
| `applicablePaymentMethod` | chỉ dùng với `COD` / `TRANSFER`, null = mọi phương thức |

Tái dùng trường có sẵn thay vì tạo trùng: `minOrder` = giá trị đơn tối thiểu, `quantity` = tổng lượt phát hành, `startDate` / `endDate` = thời gian hiệu lực.

Bảng mới `voucher_usages` (entity `VoucherUsage`):

| Cột | Ý nghĩa |
|---|---|
| `voucher_id`, `user_id`, `order_id` | ai dùng mã nào cho đơn nào |
| `code`, `discount_amount` | đọc lịch sử không cần join |
| `active` | lượt còn hiệu lực hay đã hoàn |
| `used_at`, `released_at` | thời điểm dùng / thời điểm hoàn |

Vì sao cần bảng riêng: `Voucher.usedCount` chỉ đếm tổng, không biết **ai** đã dùng. Muốn giới hạn "mỗi người N lần" và hoàn lượt khi huỷ đơn thì phải lưu từng lượt.

## API

| Method | Đường dẫn | Quyền | Việc |
|---|---|---|---|
| `GET` | `/api/vouchers/suggestions?orderTotal=&paymentMethod=` | công khai (token tuỳ chọn) | hai nhóm gợi ý + hạng tài khoản |
| `POST` | `/api/vouchers/validate` | công khai (token tuỳ chọn) | kiểm tra một mã nhập tay |

`AuthInterceptor` được mở đúng hai đường này theo kiểu **xác thực tuỳ chọn**: không có token thì coi như khách, chỉ thấy mã `ALL`; có token thì biết hạng để gợi ý mã riêng. Token hết hạn không gây lỗi, chỉ hạ xuống mức khách.

Mỗi voucher trong kết quả:

```json
{
  "code": "BACK20",
  "name": "Giảm 20% cho khách thân thiết",
  "eligible": true,
  "reason": null,
  "estimatedDiscount": 100000,
  "best": true
}
```

`reason` là lý do **cụ thể**, không phải câu chung "không hợp lệ":

- `Mã đã hết hạn` / `Chưa đến thời gian áp dụng`
- `Đã hết lượt` / `Bạn đã dùng hết lượt của mã này`
- `Cần mua thêm 100.000đ` (nêu đúng số tiền còn thiếu)
- `Chỉ dành cho khách mới` / `Chỉ dành cho khách VIP`
- `Chỉ áp dụng khi thanh toán bằng chuyển khoản`

## Quy tắc đã chọn

- **Một đơn một mã.** Hệ thống chưa có phí vận chuyển riêng nên không tồn tại loại mã "miễn phí vận chuyển" để dùng kèm. Nếu sau này thêm phí ship thì mới bổ sung quy tắc dùng kèm.
- **Mã của hạng khác không bị lộ.** `GET /suggestions` không trả về, `POST /validate` trả "Mã giảm giá không tồn tại" — không xác nhận là mã có thật.
- **Giữ lượt nguyên tử.** Dùng `UPDATE ... WHERE used_count < quantity` (xem `VoucherRepository.claimOneUsage`) thay vì đọc rồi ghi, để hai người bấm cùng lúc không làm vượt lượt phát hành.
- **Server tự tính tiền.** Số tiền giảm luôn tính từ giá trong DB và tổng đơn server kiểm lại, không dùng con số client gửi lên.
- **Chống dò mã.** `POST /validate` giới hạn 20 lần / 60 giây mỗi người hoặc mỗi IP (`app.rate-limit.voucher-validate.*`). Bộ đếm trong bộ nhớ, phạm vi một tiến trình — đủ để chống dò, không phải ràng buộc bảo mật.

## Giao diện

- Khối `VoucherPicker` trên trang thanh toán: ô nhập mã + nút "Xem mã giảm giá" mở bottom sheet (mobile) / hộp thoại (desktop) — dùng lại `components/Sheet.jsx` đã có bẫy focus, đóng bằng Esc, khoá cuộn nền.
- Mỗi mã: tên, mô tả, mã, đơn tối thiểu, hạn dùng, số tiền dự kiến giảm. Mã không dùng được **vẫn hiện** nhưng mờ, nút bị vô hiệu, kèm lý do màu đỏ.
- Nhãn "Tiết kiệm nhiều nhất" chỉ gắn cho **một** mã.
- Mã dùng được xếp trước, trong đó giảm nhiều nhất lên đầu.
- Gợi ý tự nạp lại khi giỏ hoặc phương thức thanh toán đổi.
- Khách chưa đăng nhập thấy mã chung + dòng nhắc đăng nhập để xem ưu đãi riêng.
- Trang quản trị `pages/Vouchers.jsx`: thêm ô nhập cho `name`, `audience`, `usageLimitPerUser`, `applicablePaymentMethod` và một cột "Đối tượng" trong bảng.

## Kiểm thử

`mvn -o test`: **60/60 đạt**.

- `VoucherSuggestionServiceTest` (15) — chia nhóm, ẩn mã của hạng khác, VIP hưởng quyền lợi khách cũ, lý do từng trường hợp, trần giảm của mã phần trăm, nhãn `best` duy nhất.
- `VoucherTierServiceTest` (10, chạy H2 thật) — khách mới, khách cũ, VIP theo chi tiêu, VIP theo số đơn, **đơn huỷ và đơn đang giao không được tính**, tắt ngưỡng, khách chưa đăng nhập.
- `VoucherTierServiceTest` dùng `@ActiveProfiles("test")` nên chạy trên H2 trong bộ nhớ, không chạm MySQL thật.

`npm run build`: thành công (chỉ còn cảnh báo kích thước chunk có sẵn từ trước).

## Giá trị mặc định cần duyệt

| Giá trị | Đang đặt | Ghi chú |
|---|---|---|
| `tier.vip.min-total-spent` | `2000000` (2 triệu) | **dữ liệu mẫu, chưa được duyệt** |
| `tier.vip.min-orders` | `5` | **dữ liệu mẫu, chưa được duyệt** |
| `tier.vip.window-days` | `365` | **dữ liệu mẫu, chưa được duyệt** |
| `app.rate-limit.voucher-validate.max` | `20` lần | kỹ thuật, không phải nghiệp vụ |
| `app.rate-limit.voucher-validate.window-seconds` | `60` giây | kỹ thuật |
| `Voucher.audience` mặc định | `ALL` | để voucher cũ không bị thu hẹp đột ngột |

## Lỗi có sẵn đã sửa kèm

`Voucher.isValid()` gọi thẳng `today.isAfter(endDate)` / `today.isBefore(startDate)`. Khi voucher không đặt ngày (hợp lệ theo thiết kế: để trống = không giới hạn thời gian) thì hàm này **ném NullPointerException** ngay giữa lúc tính tiền. Đã sửa thành kiểm tra null. Đây là lỗi cũ, không phải do chức năng này sinh ra, nhưng nằm trên đường đi của nó nên phải sửa.

## Chưa làm (ngoài phạm vi)

- Không xây luồng "yêu cầu đổi trả" — chức năng 2 chỉ hiển thị chính sách và lưu vết.
- Không có mã miễn phí vận chuyển (hệ thống chưa có phí ship).
- Không sửa lỗ hổng có sẵn: `POST /api/orders` lấy `customerId` từ body do client gửi, thay vì từ token.
