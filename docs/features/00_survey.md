# Bước 0 — Khảo sát hiện trạng mã nguồn Dryfood

Ghi lại đúng những gì đang có trong mã, làm cơ sở cho 5 chức năng. Mọi chỗ
không tồn tại được nêu rõ là **chưa có**, kèm phương án tối thiểu đã chọn.

## 1. Cấu trúc dự án

- Monorepo: `backend/` (Spring Boot 3.5.3, Java 21, Maven) và `frontend/` (React 18 +
  Vite 5 + Tailwind CSS 4 + Recharts + Phosphor Icons).
- Backend package gốc: `com.evomap.dryfood`, chia `config/ controller/ exception/
  model/ model/analytics/ repository/ service/ service/analytics/`.
- Không có Flyway/Liquibase. Schema do Hibernate sinh từ entity với
  `spring.jpa.hibernate.ddl-auto=update`.

## 2. Trạng thái đơn hàng

`model/Order.java` → `enum Status { PENDING, CONFIRMED, SHIPPING, DELIVERED, CANCELLED }`.

Luồng chuyển trạng thái hiện tại:

- Tạo đơn: `OrderService.create()` đặt `PENDING`, ghi một dòng lịch sử
  "Don hang duoc tao".
- Nhân viên/quản trị đổi: `PUT /api/orders/{id}/status` → `OrderService.updateStatus()`.
  Không kiểm tra thứ tự chuyển — có thể nhảy từ `PENDING` sang `DELIVERED`, hoặc từ
  `CANCELLED` sang `SHIPPING`.
- Hủy: chỉ nhân viên qua endpoint trên; khi chuyển sang `CANCELLED` thì hoàn kho.
- Khách **chưa có** đường nào để tự hủy đơn.

Lịch sử trạng thái **đã có sẵn**: entity `OrderStatusHistory`
(bảng `order_status_history`) gồm `order`, `status`, `note`, `createdAt`, đọc qua
`GET /api/orders/{id}/timeline`. Thiếu: người thực hiện (khách/nhân viên/hệ thống).
Đơn cũ không có dòng lịch sử nào (tạo trước khi bảng này ra đời) sẽ hiển thị
"Chưa có dữ liệu tiến trình".

## 3. Đơn hàng, sản phẩm, thanh toán

`Order`: `orderCode` (unique), `customer` (ManyToOne), `items` (OneToMany cascade),
`totalAmount` (**Double**), `status`, `createdAt`, `note`, `paymentMethod`,
`discountAmount` (Double), `voucherCode`.

`enum PaymentMethod { COD, TRANSFER }`. Đã có sẵn khái niệm chuyển khoản nhưng
**chưa có** trạng thái thanh toán, chưa có QR, chưa có đối soát.

- **Chưa có** trường trạng thái thanh toán (`paymentStatus`) ở bất kỳ đâu. Chỉ có
  `paymentMethod`. Đơn `TRANSFER` hiện không phân biệt đã trả hay chưa.
- **Chưa có** VNPAY hay cổng thanh toán nào. Chỉ COD và TRANSFER (ghi nhận, không
  xử lý tiền).
- **Chưa có phí vận chuyển.** `totalAmount` chỉ là tổng tiền hàng sau giảm giá.
  Storefront chỉ hiển thị *ngưỡng* miễn phí ship (`FREE_SHIPPING_THRESHOLD`) như
  thông điệp marketing, không cộng phí vào đơn.
- `enum Role { ADMIN, CUSTOMER }` trong `model/User.java`. **Chưa có** vai trò shipper,
  chưa có vai trò nhân viên riêng (ADMIN gánh cả hai).
- Tồn kho: `Product.stock` (Integer), trừ khi tạo đơn, hoàn khi hủy/xóa đơn.
- Tiền dùng `Double` ở mọi nơi (`Product.price`, `Order.totalAmount`,
  `Voucher.value/minOrder/maxDiscount`).

### Quyết định về kiểu tiền (ràng buộc "VND số nguyên")

Không đổi kiểu cột đang có (sẽ làm hỏng dữ liệu và toàn bộ API hiện tại). Thay vào đó:

- Mọi phép tính tiền mới đi qua `service/Money.java` dùng `long` + `BigDecimal`
  với `RoundingMode.HALF_UP` và scale 0.
- Giá trị lưu xuống `Double` luôn là số nguyên (đã làm tròn), nên không mất chính xác
  với VND.
- API trả về số nguyên dưới dạng số thực (`150000.0`) để không phá client cũ.

## 4. Xác thực và phân quyền

- Token Bearer lưu ở bảng `auth_tokens` (`AuthToken`), hết hạn theo thời gian.
- `config/AuthInterceptor` chặn `/api/**`:
  - Công khai: `/api/auth/register`, `/api/auth/login`, `GET /api/products*`,
    `GET /api/reviews*`, `GET /api/analytics/recommend`, `GET /api/assistant/*`.
  - `GET /api/vouchers` và `GET /api/vouchers/discount` **cần đăng nhập** (không nằm
    trong danh sách công khai).
  - Còn lại cần token hợp lệ; interceptor gắn `User` vào request attribute `user`.
- Phân quyền theo vai trò làm thủ công trong controller (`user.getRole() == ADMIN`).
- Không dùng Spring Security, không dùng annotation `@PreAuthorize`.

## 5. Địa chỉ giao hàng

- `Customer.address` và `User.address`: **một chuỗi tự do**, không tách quận/huyện,
  **không có tọa độ**.
- `Checkout.jsx` có ô `phone` và `address` nhưng **không gửi lên server** —
  `OrderRequest` chỉ nhận `customerId, note, items, paymentMethod, voucherCode`.
  Địa chỉ giao thực tế lấy từ `Customer.address`. Đây là điểm cần lưu ý: nếu khách
  sửa địa chỉ ở checkout, hiện tại thông tin đó bị bỏ đi.

## 6. Tra cứu đơn theo mã

**Chưa có.** Không có endpoint công khai nào nhận `orderCode`. Chỉ có
`GET /api/orders/{id}` (cần đăng nhập, khách chỉ xem được đơn của mình) và
`GET /api/orders` (danh sách). `OrderRepository.findByOrderCodeIgnoreCase` có sẵn
nhưng chưa được dùng ở controller nào.

Hệ quả cho chức năng 3: phần "tra cứu không đăng nhập chỉ nhận dòng thời gian" sẽ
được làm bằng một endpoint mới, không sửa endpoint cũ.

## 7. Voucher hiện có

- Entity `Voucher`: `code`, `type (PERCENT|AMOUNT)`, `value`, `maxDiscount`, `minOrder`
  (tiền tối thiểu), `startDate`/`endDate` (**LocalDate**), `quantity`, `usedCount`,
  `active`, `description`, `createdAt`.
- API: `GET /api/vouchers` (admin), `POST/PUT/DELETE` (admin),
  `GET /api/vouchers/discount?code=&orderTotal=` (xem trước giảm giá).
- Áp dụng thật khi tạo đơn: trong `OrderService.create()` — tìm theo code, kiểm tra
  `isValid()`, tính `discountFor(total)`, tăng `usedCount`, lưu `voucherCode` +
  `discountAmount`.
- Trang quản trị: `frontend/src/pages/Vouchers.jsx` (đã có CRUD).
- **Chưa có**: đối tượng khách (audience), giới hạn lượt theo từng người, bảng ghi
  nhận sử dụng, đề xuất theo hạng, giới hạn tần suất validate.
- `usedCount` đang tăng bằng đọc-sửa-ghi, **không nguyên tử** → có thể vượt lượt khi
  nhiều người đặt cùng lúc.

## 8. Phân hạng khách hàng / RFM

Có sẵn trong `service/analytics/`: `RFM.java`, `RfmSegment.java`, `AnalyticsDataService`
tính điểm R/F/M và gom nhóm. Nhưng đây là **phân tích mô tả cho trang admin**, chạy
theo yêu cầu, kết quả không lưu thành hạng của từng khách và không có API tra hạng một
khách. Không tái dùng trực tiếp được cho quyết định cấp voucher (phụ thuộc dữ liệu
snapshot, không phù hợp để chặn/cho phép một voucher ngay lúc đặt hàng).

→ Chọn phương án spec cho phép: tính hạng trực tiếp từ đơn `DELIVERED` theo cấu hình
`tier.vip.*`, và ghi rõ đây là nguồn duy nhất quyết định quyền dùng voucher.

## 9. Giỏ hàng và checkout

- `frontend/src/store/CartContext.jsx`: giỏ lưu localStorage, tính `total` ở client.
- `frontend/src/store/Checkout.jsx`: trang đặt hàng, gọi `api.createOrder(body)` với
  `items` chỉ gồm `productId` + `quantity`, cộng `paymentMethod`, `voucherCode`, `note`.
  Tổng tiền cuối cùng do server tính lại.
- `frontend/src/store/MyOrders.jsx`: lịch sử đơn + modal chi tiết + timeline.
- `frontend/src/pages/Orders.jsx`: quản lý đơn phía admin/staff.
- Không có nút hủy đơn, không có QR, không có bản đồ.

## 10. Chính sách đổi trả hiện có

- `frontend/src/store/footerContent.js` có mục `'chinh-sach-doi-tra'` hiển thị qua
  `InfoModal` (mở bằng `?info=chinh-sach-doi-tra`), dùng lại được.
- Giá trị số ngày và điều kiện đang là placeholder `'Đang cập nhật'` trong
  `siteConfig.js` (`RETURN_POLICY`).
- **Chưa có** API chính sách, **chưa có** lưu vết đồng ý trên đơn.

## 11. Những khái niệm chưa tồn tại và phương án tối thiểu

| Khái niệm | Hiện trạng | Phương án tối thiểu |
|---|---|---|
| Trạng thái thanh toán | Chưa có | Thêm enum `PaymentStatus` trên `Order`, mặc định suy ra từ phương thức cũ (COD/TRANSFER → `UNPAID`) |
| Phí vận chuyển | Chưa có | Không dựng mới. Voucher "miễn phí ship" không làm; ghi rõ lý do |
| Vai trò shipper | Chưa có | Không dựng hệ thống shipper. Chỉ tuyến kho → đích + mốc trạng thái; vị trí shipper chỉ nhận từ công cụ nội bộ phục vụ demo |
| Tọa độ địa chỉ | Chưa có | Geocode một lần khi tạo đơn (Nominatim), lưu vào đơn, cho phép ghim tay ở checkout |
| Tra cứu theo mã | Chưa có | Endpoint công khai mới, chỉ trả trạng thái + mốc thời gian |
| H2 | **Không có trong `pom.xml`**, cấu hình đang chạy MySQL | Thêm H2 phạm vi `test` để chạy test tích hợp; production vẫn MySQL |
| Migration | Chưa có Flyway/Liquibase | Mở rộng entity (`ddl-auto=update`) + ghi SQL MySQL tương đương trong tài liệu |

## 12. Rủi ro đã nhận diện

1. **`ddl-auto=update` không xóa/đổi cột**, chỉ thêm. Mọi trường mới phải nullable.
2. **`OrderService.updateStatus` không chặn chuyển trạng thái sai** — chức năng 1 cần
   chặn "đơn đã hủy không chuyển sang giao hàng", nên phải thêm kiểm tra ở đó.
3. **`usedCount` không nguyên tử** — chức năng 5 phải dùng cập nhật có điều kiện.
4. **Địa chỉ checkout không được lưu** — chức năng 3 cần địa chỉ thật để geocode;
   sẽ bổ sung nhận `address`/`phone`/tọa độ ghim ở `OrderRequest` (tương thích ngược:
   thiếu thì lấy từ `Customer`).
5. **Không có `@Version` trên `Order`** — cần cho khóa lạc quan khi hủy đơn.
