# Nền tảng dùng chung

Phần này không phải một trong 5 chức năng, nhưng là thứ cả 5 chức năng cùng dựa vào:
ghi vết ai làm gì trên đơn hàng, kiểu tiền nguyên, và hai mã lỗi HTTP mới.
Tách riêng để 5 commit sau chỉ chứa đúng phần của chức năng đó.

## 1. Lịch sử trạng thái có người thực hiện

**Vấn đề.** Bảng `order_status_history` đã có từ trước nhưng chỉ ghi `status` +
`note` + `createdAt`. Nhìn vào dòng thời gian không biết ai đổi: khách tự hủy hay
nhân viên hủy, hệ thống tự chuyển hay người bấm. Chức năng 1 (khách tự hủy) và
chức năng 4 (đối soát thanh toán) đều bắt buộc phải phân biệt được điều này.

**Đã làm.**

- Thêm `actorType` (`CUSTOMER`, `STAFF`, `SHIPPER`, `SYSTEM`) và `actorName` vào
  `OrderStatusHistory`. Cả hai nullable nên **đơn cũ không bị ảnh hưởng** — dòng
  lịch sử cũ đọc ra sẽ hiển thị "Hệ thống".
- Không lưu email vào `actorName` (tránh lộ dữ liệu qua API lịch sử).
- Gom việc đổi trạng thái về **một chỗ duy nhất**: `OrderService.applyStatus(...)`.
  Mọi thay đổi trạng thái trong hệ thống đều đi qua đây nên không thể có chuyện đổi
  trạng thái mà quên ghi lịch sử.
- Giữ nguyên chữ ký cũ `updateStatus(id, status, note)` để không phá vỡ lời gọi
  đang có (mặc định coi là `STAFF`). Thêm bản 5 tham số có `actor`/`actorName`.
- `PUT /api/orders/{id}/status` nay truyền tên người đang đăng nhập vào lịch sử.

**Hai quy tắc nghiệp vụ được đặt ở đây, dùng chung cho mọi chức năng:**

1. **Đơn đã hủy là trạng thái cuối.** Trước đây có thể chuyển một đơn `CANCELLED`
   sang `SHIPPING`. Nay bị chặn bằng `ConflictException` (HTTP 409). Nếu không chặn,
   đơn đã hoàn kho lại bị giao đi — sai cả tồn kho lẫn tiền.
2. **Hủy đơn tự hoàn kho**, đúng một lần, ở đúng một chỗ.

## 2. Đơn cũ không có lịch sử

Đơn tạo trước khi bảng lịch sử ra đời sẽ không có dòng nào. `timeline()` khi đó trả
về **một** dòng dựng từ trạng thái + ngày tạo thật của đơn, ghi rõ
"Trạng thái ghi nhận từ đơn cũ (chưa có lịch sử chi tiết)".

Đây không phải bịa dữ liệu: trạng thái và thời điểm đều là dữ liệu có thật, chỉ là
không có lịch sử từng bước. Thà một dòng đúng còn hơn một dòng thời gian trống.

## 3. Tiền là số nguyên VND

**Vấn đề.** Toàn bộ hệ thống đang lưu tiền trong cột `Double`
(`Order.totalAmount`, `Product.price`, `Voucher.value`…). Yêu cầu là VND số nguyên.

**Đã chọn.** Không đổi kiểu cột. Đổi kiểu cột `Double` → `BIGINT` trên cơ sở dữ liệu
đang có dữ liệu thật sẽ phải migrate, và mọi API trả về sẽ đổi từ `150000.0` sang
`150000`, làm hỏng client hiện tại. Thay vào đó:

- Thêm `service/Money.java`: mọi phép tính tiền mới dùng `long` + `BigDecimal`,
  `scale 0`, `RoundingMode.HALF_UP`.
- Giá trị ghi xuống cột `Double` **luôn là số nguyên đã làm tròn**, nên không mất
  chính xác với VND (đơn vị nhỏ nhất là 1 đồng, không có phần lẻ).
- Test khẳng định điều này: `MoneyTest`.

Nếu sau này tách riêng cơ sở dữ liệu mới, đổi sang `BIGINT` chỉ là việc của tầng
lưu trữ, không phải sửa lại nghiệp vụ.

## 4. Hai mã lỗi mới

| Ngoại lệ | HTTP | Dùng khi |
|---|---|---|
| `ForbiddenException` | 403 | Đã đăng nhập nhưng không phải chủ tài nguyên (khách A hủy đơn khách B) |
| `ConflictException` | 409 | Trạng thái hiện tại không cho phép thao tác (đơn đã hủy, đơn đã giao cho vận chuyển) |

Trước đây hệ thống chỉ có 400/401/404/500. Phân biệt 403 với 401 rất cần cho chức
năng 1: khách chưa đăng nhập phải được mời đăng nhập, còn khách đăng nhập rồi mà
không phải chủ đơn thì phải báo "không có quyền", hai việc xử lý khác nhau ở
frontend.

## 5. H2 cho test

`pom.xml` trước đây không có H2, nên không thể chạy test tích hợp mà không cần MySQL
thật. Thêm `com.h2database:h2` với **`<scope>test</scope>`** — không lọt vào jar
production, production vẫn MySQL.

`src/test/resources/application-test.properties` cấu hình H2 chế độ `MODE=MySQL`
để cú pháp gần với production, `ddl-auto=create-drop`, và các ngưỡng nghiệp vụ nhỏ
để test dễ kiểm tra.

Đây là phụ thuộc duy nhất được thêm vào backend, và chỉ ở phạm vi test.

## 6. Ảnh hưởng tới chức năng sau

- Chức năng 1 (khách hủy) dùng `applyStatus` với `Actor.CUSTOMER` và dựa vào chặn
  trạng thái cuối ở đây.
- Chức năng 2 (chính sách đổi trả) ghi vết đồng ý thành trường trên đơn, không cần
  bảng mới.
- Chức năng 3 (theo dõi) đọc thẳng `timeline()` này để vẽ dòng thời gian.
- Chức năng 4 (đối soát) ghi các mốc thanh toán qua `applyStatus` với `Actor.STAFF`.
- Chức năng 5 (voucher) dùng `Money` để tính giảm giá.

## 7. Kiểm chứng

```
mvn test -Dtest='MoneyTest,OrderStatusFlowTest'
Tests run: 15, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

`OrderStatusFlowTest` chạy trên H2 và kiểm tra 6 tình huống: ghi lịch sử kèm người
thực hiện, đổi trùng trạng thái không sinh rác, hủy hoàn kho, đơn hủy là trạng thái
cuối, từ chối trạng thái không hợp lệ, và dòng thời gian của đơn cũ không bị trống.
