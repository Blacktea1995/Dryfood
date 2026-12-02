# Chức năng 4 — Thanh toán chuyển khoản bằng mã QR

Trạng thái: **đã hoàn thành**, chờ duyệt các giá trị mặc định ở mục 6.

## 1. Luồng nghiệp vụ

Có **ba** trạng thái thanh toán, không nhiều hơn:

```
UNPAID ──(khách bấm "Tôi đã chuyển khoản")──▶ AWAITING_VERIFICATION
                                                     │
                              (nhân viên xác nhận) ──┼──▶ PAID
                              (nhân viên từ chối)  ──┴──▶ UNPAID  (kèm lý do)
```

Điểm quan trọng: **khách không bao giờ tự đánh dấu "đã trả tiền"**. Nút của khách chỉ
đưa đơn sang `AWAITING_VERIFICATION` — nghĩa là "tôi khai đã chuyển". Chỉ tài khoản
nhân viên mới gọi được endpoint chuyển sang `PAID`. Đây là ranh giới tiền bạc nên nó
nằm ở server, không phải ở việc ẩn nút trên giao diện.

Từ chối thanh toán **bắt buộc có lý do** và trả đơn về `UNPAID`, để khách bấm lại được.
Không có trạng thái "từ chối" riêng: nếu có, mỗi lần từ chối lại sinh thêm một trạng
thái phải xử lý ở mọi câu query, trong khi thông tin cần giữ chỉ là lý do.

### Ảnh hưởng lên vòng đời đơn

Huỷ đơn chuyển khoản đã `PAID` thì đơn được gắn `refundStatus = PENDING_REVIEW` để
nhân viên biết còn phải hoàn tiền; xác nhận hoàn xong thì `REFUNDED`. Đơn COD huỷ
không đụng tới hai trường này.

## 2. Quyết định thiết kế: **không** thêm `PaymentMethod.BANK_TRANSFER`

Ban đầu tôi định thêm một giá trị `BANK_TRANSFER` bên cạnh `TRANSFER` đang có. Đã bỏ.

Lý do: `TRANSFER` **đã** nghĩa là chuyển khoản. Thêm giá trị thứ hai cho cùng một
nghĩa sẽ chẻ đôi dữ liệu cũ — mọi câu query, mọi báo cáo, mọi bộ lọc đều phải kiểm
tra cả hai giá trị, và một chỗ quên là đơn biến mất khỏi danh sách. QR chỉ là **cách
trình bày** của việc chuyển khoản, không phải một phương thức thanh toán mới.

Nên `Order.PaymentMethod` vẫn đúng hai giá trị: `COD`, `TRANSFER`.

## 3. Mã QR

Dùng chuẩn **EMVCo/VietQR** dựng bằng tay trong `VietQrBuilder` (không thêm thư viện
ngoài, chỉ cộng chuỗi theo spec):

- `00` Payload Format Indicator = `01`
- `01` Point of Initiation = `12` (QR một lần, có sẵn số tiền)
- `38` Merchant Account Information → `00` = `A000000727` (Napas), `01` chứa BIN ngân
  hàng + số tài khoản, `02` = `QRIBFTTA`
- `53` Currency = `704` (VND)
- `54` Số tiền
- `58` Quốc gia = `VN`
- `62` → `08` Nội dung chuyển khoản: `DRYFOOD <mã đơn>`

Mỗi trường có tiền tố 2 số ID + 2 số độ dài + giá trị; cuối cùng là `6304` + CRC16-CCITT.
CRC được kiểm tra bằng test độc lập (`VietQrBuilderTest`, 10 test) chứ không chỉ "chạy
không lỗi".

Nội dung chuyển khoản mang mã đơn để cửa hàng đối soát được sao kê với đơn.

## 4. Bảo mật

| Dữ liệu | Ai đọc được |
| --- | --- |
| `GET /api/policies/payment` | công khai, **chỉ trả boolean** `bankTransferEnabled` |
| `GET /api/orders/{id}/payment` | chỉ chủ đơn (server trả 403 nếu không phải) |
| `POST /api/orders/{id}/payment-claim` | chỉ chủ đơn |
| `POST /api/orders/{id}/payment-confirm` | chỉ ADMIN, chặn ở `AuthInterceptor` **và** kiểm tra lại ở controller |
| `POST /api/orders/{id}/payment-reject` | chỉ ADMIN, như trên |

Endpoint công khai cố ý **không** trả số tài khoản: nó không cần đăng nhập nên ai gọi
cũng được, mà số tài khoản chỉ nên đến tay người thật sự có đơn.

Chưa cấu hình ngân hàng (`payment.bank.*` rỗng) thì `bankTransferEnabled = false`, và
giao diện **ẩn hẳn** lựa chọn chuyển khoản — thay vì hiện một số tài khoản bịa để khách
chuyển tiền thật vào. Nếu khách đang chọn chuyển khoản mà cấu hình bị tắt, checkout tự
đưa về COD.

## 5. Huỷ đơn do quá hạn (tuỳ chọn, mặc định TẮT)

`PaymentExpiryTask` quét đơn `TRANSFER` chưa trả tiền quá `payment.transfer.expire-minutes`
rồi huỷ, hoàn lại tồn kho, ghi lịch sử với người thực hiện là "Hệ thống".

- Mặc định `0` = **tắt hẳn**. Đây là hành vi xoá đơn của khách, nên nó phải do người
  vận hành bật có ý thức, không bật sẵn.
- Bật thì cần `@EnableScheduling` — đã thêm vào `DryfoodApplication`.
- Câu query lọc dùng `paymentStatus IN :paid` truyền qua `@Param`, **không** nhúng
  `Order.PaymentStatus.PAID` vào JPQL: enum lồng nhau biên dịch được nhưng nổ lúc chạy.
  Có test H2 thật (`OrderPaymentQueryTest`, 8 test) chạy đúng câu query này.

## 6. Giá trị mặc định tôi đã đặt — **cần anh/chị duyệt**

| Cấu hình | Giá trị đang đặt | Ghi chú |
| --- | --- | --- |
| `payment.bank.bin` | `${BANK_BIN:}` — **rỗng** | Mã BIN ngân hàng, lấy từ biến môi trường |
| `payment.bank.account-no` | `${BANK_ACCOUNT_NO:}` — **rỗng** | Số tài khoản nhận tiền |
| `payment.bank.account-name` | `${BANK_ACCOUNT_NAME:}` — **rỗng** | Tên chủ tài khoản |
| `payment.bank.name` | `${BANK_NAME:}` — **rỗng** | Tên ngân hàng hiển thị |
| `payment.transfer.expire-minutes` | `0` (tắt) | Số phút trước khi tự huỷ đơn chưa trả |
| `payment.transfer.sweep-ms` | `300000` (5 phút) | Chu kỳ quét |
| Tiền tố nội dung CK | `DRYFOOD` | Hằng số `BankTransferService.CONTENT_PREFIX` |
| Thời gian chờ ban đầu của task | `60` giây | `initialDelay` |

Bốn giá trị ngân hàng **cố ý để rỗng trong mã nguồn**: đó là thông tin thật của cửa
hàng, không được commit. Điền qua biến môi trường khi triển khai (xem `.env.example`).
Giá trị giả chỉ nằm ở `src/test/resources/application-test.properties`.

Hệ quả của việc để rỗng: tính năng chuyển khoản **ẩn** trên giao diện cho đến khi cấu
hình. Đây là trạng thái an toàn, không phải lỗi.

## 7. Thay đổi kỹ thuật

**Backend**
- `service/VietQrBuilder.java` — dựng chuỗi VietQR + CRC16.
- `service/BankTransferService.java` — đọc cấu hình, tạo `PaymentInfo`, kiểm tra hạn.
- `service/PaymentService.java` — chuyển trạng thái thanh toán, kiểm tra quyền chủ đơn.
- `service/OrderCancellationService.java` — **một** đường huỷ duy nhất cho khách, nhân
  viên và hệ thống; hoàn tồn kho, hoàn lượt voucher.
- `service/PaymentExpiryTask.java` — quét đơn quá hạn.
- `controller/PaymentController.java` — 4 endpoint thanh toán.
- `controller/PolicyController.java` — thêm `GET /api/policies/payment`.
- `controller/OrderController.java` — thêm `POST /api/orders/{id}/cancel`, nhận
  `?paymentStatus=` khi liệt kê.
- `repository/OrderRepository.java` — `findByPaymentStatusWithItems*`, `findExpiredUnpaidTransfers`.
- `model/Order.java` — `paymentStatus`, `paymentClaimedAt`, `paidAt`, `paidBy`,
  `paymentNote`, `cancelledAt`, `cancelledBy`, `cancelReason`, `refundStatus`.
- `config/AuthInterceptor.java` — endpoint công khai; `payment-confirm`/`payment-reject` chỉ ADMIN.
- `DryfoodApplication.java` — `@EnableScheduling`.

**Frontend**
- `store/BankTransferModal.jsx` — QR, nút sao chép, hướng dẫn 3 bước, nút "Tôi đã chuyển khoản".
- `store/CancelOrderModal.jsx` — chọn lý do, bắt buộc ghi chú với "Lý do khác".
- `store/Checkout.jsx` — ẩn lựa chọn chuyển khoản khi chưa cấu hình; mở QR ngay sau khi đặt.
- `store/MyOrders.jsx` — mở lại QR, nút huỷ đơn, hiển thị hoàn tiền.
- `pages/Orders.jsx` — lọc theo trạng thái thanh toán, khối đối soát cho nhân viên.
- `api/client.js` — `getOrderPayment`, `claimTransferred`, `confirmPayment`, `rejectPayment`,
  `cancelOrder`, `getPaymentPolicy`, `getOrdersForStaff`.
- `store/Ui.jsx` — thêm icon `Copy`, `Check`, `XCircle`, `ArrowClockwise`.
- `package.json` — thêm `qrcode.react`.

**Test**
- `VietQrBuilderTest` (10), `PaymentAndCancelFlowTest` (23), `OrderPaymentQueryTest` (8),
  `CancelReasonContractTest` (4).
- `CancelReasonContractTest` đọc file JSX và so **từng chữ** danh sách lý do huỷ với
  `OrderCancellationService.CUSTOMER_REASONS`. Lệch một dấu là khách bấm huỷ và nhận 400
  mà không có gì báo lỗi lúc build — nên phải khoá bằng test.

Toàn bộ backend: **105 test, 0 lỗi**. Frontend: `npm run build` thành công.

## 8. Việc còn lại (không làm trong lần này)

- Chưa có màn hình nhập tay mã giao dịch ngân hàng; đối soát dựa trên sao kê và mã đơn
  trong nội dung chuyển khoản.
- Chưa có upload ảnh biên lai.
- Chưa có webhook ngân hàng — cần hợp đồng với ngân hàng, ngoài phạm vi nhiệm vụ.
