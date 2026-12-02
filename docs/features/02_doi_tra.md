# Chức năng 2 — Chính sách đổi trả khi thanh toán

## Mục tiêu

Khi khách bấm **Đặt hàng** ở trang thanh toán, hệ thống hiện modal tóm tắt chính
sách đổi trả. Khách bắt buộc đọc và tick đồng ý thì mới gửi được đơn. Hệ thống
lưu lại vết đồng ý (đã đồng ý hay chưa, theo phiên bản chính sách nào, lúc nào).

Không xây luồng "yêu cầu đổi trả" trong lần này — chỉ hiển thị chính sách và lưu vết.

## Thay đổi phía backend

### Cấu hình chính sách

`backend/src/main/resources/application.properties`:

```properties
app.return-policy.version=2026-01
app.return-policy.days=7
app.return-policy.condition=...
app.return-policy.process=...
```

Để trống một khoá bất kỳ thì service trả `"Đang cập nhật"` thay vì một con số bịa.
`ReturnPolicyService.isConfigured()` cho biết chính sách đã được cấu hình thật chưa.

> **Tiếng Việt trong `.properties`**: Spring Boot nạp `.properties` theo ISO-8859-1,
> nên chữ có dấu bị lỗi bảng mã (`Sản phẩm` → `Sáº£n pháº©m`). Hai giá trị chính sách
> được ghi bằng escape Unicode (`\u1EA3n`) — cách chuẩn của định dạng này. Dòng chú
> thích ngay trên mỗi khoá giữ nguyên chữ đọc được để người sửa file vẫn đọc được.
>
> Việc này được kiểm chứng bằng test thật, không phải đọc mắt:
> `ApplicationPropertiesEncodingTest` nạp chính file `application.properties` thật qua
> `PropertiesPropertySourceLoader` và so khớp từng ký tự.

### API

`GET /api/policies/return` — công khai, không cần đăng nhập (khách phải đọc được
chính sách trước khi có tài khoản). Trả về:

```json
{ "version": "2026-01", "days": "7", "condition": "...", "process": "...", "configured": true }
```

Đã thêm `/api/policies` vào danh sách GET công khai của `AuthInterceptor`.

### Lưu vết trên đơn hàng

`Order` thêm ba cột (đều cho phép null, nên đơn cũ vẫn đọc được):

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `returnPolicyAccepted` | `Boolean` | Khách đã tick đồng ý hay chưa |
| `returnPolicyVersion` | `String` | Phiên bản chính sách đã đồng ý |
| `returnPolicyAcceptedAt` | `LocalDateTime` | Thời điểm đồng ý |

**Server là nguồn tin về phiên bản**: `returnPolicyVersion` do server điền từ cấu
hình, không tin giá trị client gửi lên.

### Chặn tạo đơn khi thiếu cờ đồng ý

`OrderController.create`: với đơn của khách hàng (`CUSTOMER`), thiếu
`returnPolicyAccepted = true` thì trả **400**. Đơn do quản trị viên tạo hộ
(`ADMIN`) không bị chặn, để không làm hỏng chức năng tạo đơn sẵn có.

## Thay đổi phía frontend

- `src/store/ReturnPolicyModal.jsx` — modal xác nhận: thời hạn, điều kiện, quy trình,
  liên kết "Xem chính sách đầy đủ", ô tick bắt buộc, nút "Xác nhận đặt hàng"
  (vô hiệu tới khi tick) và nút "Quay lại".
- `src/components/Sheet.jsx` — khung modal dùng chung: bẫy focus, đóng bằng Esc,
  khóa cuộn nền, mobile trượt lên như bottom sheet. Tách ra vì chức năng 1, 3, 4
  cũng cần đúng những hành vi này.
- `src/store/Checkout.jsx` — nút Đặt hàng mở modal thay vì gửi đơn ngay; chỉ gọi
  `api.createOrder` sau khi khách đã tick.
- `footerContent.applyServerReturnPolicy()` — đồng bộ nội dung "Chính sách đổi trả"
  ở footer với giá trị thật từ server, tránh cảnh modal tóm tắt hiện `7 ngày` còn
  modal footer hiện "Đang cập nhật".
- `api.getReturnPolicy()` — gọi `GET /api/policies/return`.

### Tái dùng thay vì viết lại

"Xem chính sách đầy đủ" mở đúng `InfoModal` sẵn có với slug `chinh-sach-doi-tra`,
không viết nội dung chính sách lần thứ hai. Hai modal không mở đồng thời: bấm liên
kết sẽ đóng modal xác nhận trước (cả hai đều nghe Esc, và z-index xếp chồng nhau).

## Kiểm thử

```
cd backend && ./mvnw-dl/apache-maven-3.9.9/bin/mvn -o test
→ Tests run: 35, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS

cd frontend && npm run build
→ ✓ built in 13.46s
```

Test liên quan:

- `ApplicationPropertiesEncodingTest` — tiếng Việt trong `application.properties` đọc đúng.
- `ReturnPolicyServiceTest` (3) — có cấu hình / để trống / `isConfigured`.
- `OrderStatusFlowTest` (6) — đơn tạo mới lưu đúng vết đồng ý; đơn không có cờ vẫn tạo được ở tầng service.

## Giá trị mặc định cần chủ cửa hàng duyệt

Đây là **dữ liệu mẫu do người phát triển đặt, chưa được duyệt**. Sửa trong
`application.properties` trước khi chạy thật:

| Khoá | Giá trị đang đặt | Ghi chú |
| --- | --- | --- |
| `app.return-policy.version` | `2026-01` | Mã phiên bản, chỉ để phân biệt các lần sửa chính sách |
| `app.return-policy.days` | `7` | Số ngày đổi trả — **cần số thật** |
| `app.return-policy.condition` | "Sản phẩm còn nguyên seal, còn hóa đơn, lỗi do nhà sản xuất hoặc giao sai mặt hàng." | Điều kiện — **cần duyệt lại câu chữ** |
| `app.return-policy.process` | "Liên hệ hotline để thông báo, cửa hàng xác nhận điều kiện, gửi hàng về để kiểm tra, đổi sản phẩm hoặc hoàn tiền." | Quy trình — **cần duyệt lại câu chữ** |

Phía frontend vẫn giữ `RETURN_POLICY = { days: 'Đang cập nhật', condition: 'Đang cập nhật' }`
làm giá trị dự phòng khi mất mạng — không phải nguồn dữ liệu chính.
