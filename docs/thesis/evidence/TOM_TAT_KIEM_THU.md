# Tóm tắt kết quả kiểm thử

Mọi số liệu dưới đây được trích từ log thật trong cùng thư mục `evidence/`.
Thời điểm chạy: 24/11/2026, môi trường cục bộ (backend `http://localhost:8080`,
frontend `http://localhost:5173`), cơ sở dữ liệu MySQL `dryfood` trên máy phát triển.

## 1. Kiểm thử đơn vị (JUnit 5 qua Maven)

Lệnh: `mvn -o test` trong thư mục `backend/`. Log đầy đủ: `mvn_test_log.txt`.

| Lớp kiểm thử | Số test | Thất bại | Lỗi | Bỏ qua |
|---|---|---|---|---|
| `AnalyticsValidatorTest` | 5 | 0 | 0 | 0 |
| `ForecastEngineTest` | 3 | 0 | 0 | 0 |
| `RfmRecencyTest` | 4 | 0 | 0 | 0 |
| `OpenAiParseTest` | 4 | 0 | 0 | 0 |
| **Tổng** | **16** | **0** | **0** | **0** |

Kết luận của Maven: `BUILD SUCCESS`, tổng thời gian 4,907 s.

## 2. Kiểm thử tích hợp API (HTTP thật)

Script: `tests/api_test.py`; báo cáo máy đọc: `api_test_result.json`.

- Tổng số yêu cầu: **68**
- Đạt kỳ vọng: **68**
- Không đạt: **0**

Phân nhóm chức năng được kiểm thử:

| Nhóm | Nội dung |
|---|---|
| Xác thực | Đăng ký (201), trùng email (400), thiếu mật khẩu (400), sai mật khẩu (401), `GET /me` (200), không token (401), token sai (401), đăng xuất (204) rồi `GET /me` trả 401 |
| Sản phẩm | Danh sách, danh mục, tìm theo từ khoá, lọc danh mục, sắp xếp + phân trang, sắp xếp không hợp lệ (400), chi tiết (200), không tồn tại (404) |
| Phân quyền | Tài khoản CUSTOMER gọi các tuyến quản trị đều bị từ chối với **401** |
| Đơn hàng | Tạo đơn (201), vượt tồn kho (400), giỏ rỗng (400), không token (401), danh sách, chi tiết, dòng thời gian; kiểm tra tồn kho giảm đúng sau khi đặt |
| Giảm giá | Danh sách, xem trước giảm giá theo mã, tạo mới bị chặn với CUSTOMER (401) |
| Đánh giá | Danh sách theo sản phẩm, tạo mới (201), số sao ngoài 1–5 (400) |
| Trợ lý ảo | Hỏi đáp thường, câu hỏi rỗng, tra cứu theo mã đơn vừa tạo (trả về đúng mã, trạng thái, tổng tiền) |
| Quản trị | Năm tuyến `dashboard/*` (200); `analytics/snapshot`, `analytics/segments/{segment}/customers`, `analytics/export/csv` (200); ba tuyến `export/*.csv` (200); tạo sản phẩm (201), trùng SKU (**409**), cập nhật (200), điều chỉnh tồn kho (200), tồn kho âm (400), xoá (204); chuyển trạng thái đơn (200), trạng thái không hợp lệ (400) |

### Khác biệt giữa frontend và backend được ghi nhận trong lần chạy này

Năm đường dẫn sau được mã nguồn frontend gọi nhưng **backend không cài đặt**, nên trả về
`500` với thông báo `No static resource ...`:

- `GET /api/analytics/rfm`
- `GET /api/analytics/forecast`
- `GET /api/analytics/demand`
- `GET /api/analytics/insights`
- `GET /api/analytics/recommend`

Ngoài ra ba tuyến xuất CSV chỉ chấp nhận `Accept: text/csv`; nếu client gửi
`Accept: application/json` thì trả `500` với thông báo `No acceptable representation`.
Đây là hành vi thật của mã nguồn hiện tại, được nêu trung thực trong báo cáo thay vì
được mô tả như đã hoạt động đúng.

## 3. Ghi chú về dữ liệu và bảo mật

- Không có thông tin đăng nhập nào bị in ra log, báo cáo hay ảnh chụp. Mật khẩu tài khoản
  quản trị được đọc từ biến môi trường `DF_ADMIN_PASSWORD` khi chạy script.
- Tài khoản và đơn hàng dùng cho kiểm thử được sinh ngẫu nhiên cho mỗi lần chạy
  (tiền tố `kt_` cho email, `KT-` cho SKU) và chỉ ghi vào cơ sở dữ liệu phát triển cục bộ.
- Một số bản ghi kiểm thử có thể còn lại trong cơ sở dữ liệu phát triển sau khi chạy;
  chúng không ảnh hưởng tới dữ liệu thật và không được dùng trong báo cáo.
