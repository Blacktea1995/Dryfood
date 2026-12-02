# Chức năng 1 — Khách tự hủy đơn hàng

Trạng thái: **đã hoàn thành**, chờ duyệt các giá trị mặc định ở mục 6.

## 1. Ai được hủy, khi nào

| Trạng thái đơn | Khách tự hủy | Nhân viên hủy |
| --- | --- | --- |
| `PENDING` (chờ xác nhận) | ✅ | ✅ |
| `CONFIRMED` (đã xác nhận) | ✅ | ✅ |
| `SHIPPING` (đang giao) | ❌ 409 | ✅ |
| `DELIVERED` (đã giao) | ❌ 409 | ✅ (ghi lý do) |
| `CANCELLED` (đã hủy) | trả nguyên trạng thái, không lỗi | như khách |

Ranh giới là **hàng đã rời kho chưa**. Từ `SHIPPING` trở đi, hủy nghĩa là hàng đang
trên đường và cửa hàng chịu thiệt thật, nên khách không tự hủy được — phải gọi cửa
hàng. Nhân viên vẫn hủy được vì có tình huống chính đáng (khách không nhận, thất lạc).

Đơn đã hủy là **trạng thái cuối**: không chuyển sang `SHIPPING`/`DELIVERED` được nữa
(`OrderService.applyStatus` ném 409). Nếu không chặn, một đơn đã hoàn kho lại có thể
được đánh dấu "đã giao", và tồn kho thật lệch khỏi sổ.

## 2. Một đường hủy duy nhất

`OrderCancellationService.doCancel(...)` là chỗ **duy nhất** đổi đơn sang `CANCELLED`.
Ba đường vào đều đi qua nó:

1. khách tự hủy (`POST /api/orders/{id}/cancel`),
2. nhân viên hủy trên trang quản lý,
3. hệ thống hủy đơn chuyển khoản quá hạn.

Lý do: mỗi đường phải làm đủ bốn việc — đổi trạng thái, hoàn tồn kho, hoàn lượt
voucher, ghi lịch sử. Nếu mỗi nơi tự làm, sớm muộn có một nơi quên hoàn kho, và tồn
kho lệch đi mà không ai phát hiện vì không có lỗi nào được ném ra.

## 3. Hủy xong làm gì

- **Hoàn tồn kho**: cộng lại đúng số lượng từng dòng hàng.
- **Hoàn lượt voucher**: vô hiệu bản ghi `VoucherUsage` và giảm bộ đếm đã dùng, để mã
  không bị "khoá" bởi một đơn đã hủy.
- **Ghi vết**: `cancelledAt`, `cancelledBy`, `cancelReason`, một dòng lịch sử có
  `actorType` (`CUSTOMER`/`STAFF`/`SYSTEM`) và tên người thực hiện.
- **Đánh dấu cần hoàn tiền** theo trạng thái thanh toán:

| Thanh toán | Sau khi hủy |
| --- | --- |
| COD | không đụng gì, không mất tiền |
| `TRANSFER` + `UNPAID` | không đụng gì |
| `TRANSFER` + `AWAITING_VERIFICATION` | `refundStatus = PENDING_REVIEW` |
| `TRANSFER` + `PAID` | `refundStatus = PENDING_REVIEW` |

`PENDING_REVIEW` là **ghi nhận để nhân viên xử lý tay**, không phải hoàn tiền tự động.
Hệ thống chưa có cổng hoàn tiền; gọi API hoàn tiền mà dự án không có thì không làm gì
cả mà lại tưởng đã hoàn. Giao diện khách hiện "Nhóm sẽ kiểm tra và liên hệ để hoàn
tiền", trang nhân viên hiện nhãn "Cần hoàn tiền".

**Hủy hai lần không hoàn kho hai lần.** Gọi lại trên đơn đã hủy trả về nguyên trạng
thái thay vì lỗi — nếu ném lỗi, người dùng bấm lại sẽ thấy thông báo sai, còn nếu
chạy lại toàn bộ phần thân thì tồn kho bị cộng hai lần cho một đơn.

## 4. Lý do hủy

Bắt buộc chọn, không cho hủy "trống lý do" — lý do là dữ liệu cửa hàng dùng để biết vì
sao mất đơn và để xử lý hoàn tiền.

Bốn lý do có sẵn + "Lý do khác" (bắt buộc nhập, tối đa **200 ký tự**):

1. Đổi ý, không muốn mua nữa
2. Đặt nhầm sản phẩm
3. Tìm được giá tốt hơn ở nơi khác
4. Thay đổi địa chỉ hoặc thời gian nhận hàng
5. Lý do khác (kèm ghi chú)

Chọn lý do có sẵn mà vẫn ghi chú thì ghi chú được ghép vào, không bị mất.

**Hai bên phải khớp từng chữ.** Server so khớp chuỗi, nên lệch một dấu là khách bấm
"Xác nhận hủy" và nhận 400 — mà không có gì báo lỗi lúc build. `CancelReasonContractTest`
đọc thẳng file JSX và so từng dòng với `OrderCancellationService.CUSTOMER_REASONS`,
đồng thời khoá luôn giới hạn 200 ký tự.

## 5. Giao diện

- Nút **"Hủy đơn"** hiện ở cả danh sách đơn và chi tiết đơn, chỉ khi còn hủy được.
- Cờ `canCancel` do **server** tính và trả kèm mỗi đơn; giao diện đọc cờ đó thay vì
  tự đoán lại luật. Hai nguồn sự thật cho cùng một luật thì khi luật đổi, một bên quên
  và khách bấm nút nhận lỗi.
- Modal: chọn lý do, nút "Xác nhận hủy" / "Quay lại", nút bị vô hiệu khi lý do "khác"
  chưa có ghi chú, có trạng thái "Đang hủy..." để không bấm hai lần.
- Hủy xong: cập nhật theo phản hồi của server, hiện toast "Đã hủy đơn hàng.", nút hủy
  biến mất.
- Server trả **409** thì hiện đúng câu *"Đơn đã được giao cho đơn vị vận chuyển nên
  không thể hủy."* và nạp lại đơn. Modal **không** tự đóng, vì đóng ngay là nuốt mất
  câu giải thích vừa hiện.

Để phân biệt 409 với lỗi khác, `api/client.js` gắn `err.status` vào lỗi ném ra. Trước
đó lỗi chỉ có `message` nên nơi gọi phải so chuỗi — mỏng manh và sẽ hỏng khi đổi câu chữ.

## 6. Giá trị mặc định tôi đã đặt — **cần anh/chị duyệt**

| Giá trị | Đang đặt | Ghi chú |
| --- | --- | --- |
| Trạng thái cho khách hủy | `PENDING`, `CONFIRMED` | Khai báo một chỗ: `cancellableStatuses()` |
| Số lý do có sẵn | 4 + "Lý do khác" | Đúng danh sách trong yêu cầu |
| Độ dài ghi chú tối đa | 200 ký tự | Theo yêu cầu |
| Độ dài lý do tối đa | 200 ký tự | Tôi tự đặt, chưa có trong yêu cầu |
| Mã lỗi | 403 / 404 / 409 | Theo yêu cầu |
| Đơn `AWAITING_VERIFICATION` khi hủy | `PENDING_REVIEW` | Theo yêu cầu |
| Hoàn tiền tự động | **không có** | Cố ý: dự án chưa có cổng hoàn tiền |

## 7. Thay đổi kỹ thuật

**Backend**
- `service/OrderCancellationService.java` — toàn bộ luật hủy.
- `controller/OrderController.java` — `POST /api/orders/{id}/cancel` (body `reason`, `note`).
- `model/Order.java` — `isCanCancel()` (`@Transient`, tính từ trạng thái), `cancelledAt`,
  `cancelledBy`, `cancelReason`, `refundStatus`.
- `service/OrderService.java` — `applyStatus` chặn đơn đã hủy, chuyển hủy về service trên.
- `config/AuthInterceptor.java` — cho phép `POST /api/orders/**/cancel` với khách.

**Frontend**
- `store/CancelOrderModal.jsx` — chọn lý do, ghi chú, xử lý 409.
- `store/MyOrders.jsx` — nút hủy ở danh sách và chi tiết, toast, khối thông tin hủy/hoàn tiền.
- `pages/Orders.jsx` — lý do hủy, người hủy, thời điểm, nhãn "Cần hoàn tiền"/"Đã hoàn tiền".
- `api/client.js` — `cancelOrder`, gắn `err.status`.

**Test** (`PaymentAndCancelFlowTest`, 25 test)
- hủy hợp lệ hoàn kho đúng số lượng; hủy hai lần không hoàn kho hai lần;
- đơn đang giao bị chặn 409; người khác hủy bị 403;
- thiếu lý do bị từ chối; "Lý do khác" bắt buộc ghi chú; ghi chú quá 200 ký tự bị từ chối;
- đơn đã khai chuyển khoản hoặc đã trả tiền → `PENDING_REVIEW`; đơn chưa thu tiền → không;
- hoàn lượt voucher và bộ đếm tổng;
- nhân viên hủy được đơn đang giao, khách thì không;
- cờ `canCancel` khớp luật của server;
- đơn đã hủy không chuyển sang `SHIPPING` được.

Toàn bộ backend: **107 test, 0 lỗi**. Frontend: `npm run build` thành công.

## 8. Việc còn lại (không làm trong lần này)

- Chưa có nút "Xác nhận đã hoàn tiền" cho nhân viên trên giao diện; hiện chỉ hiển thị
  nhãn `PENDING_REVIEW`/`REFUNDED`.
- Chưa có thông báo (email/SMS) cho khách khi đơn bị hủy.
- Chưa có yêu cầu đổi trả — đúng phạm vi nhiệm vụ (chỉ chức năng 2 hiển thị chính sách).
