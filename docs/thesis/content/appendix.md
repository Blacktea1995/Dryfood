# PHỤ LỤC

Phụ lục gồm ba phần: bảng đầy đủ bốn mươi sáu điểm cuối API của hệ thống, hướng dẫn chạy hệ thống trên máy cục bộ, và trích đoạn nguyên văn kết quả kiểm thử. Phần này không đánh số trang theo quy định về trình bày của báo cáo.

## Phụ lục A. Danh sách đầy đủ các điểm cuối API

Bảng dưới đây được lập bằng cách đọc toàn bộ các chú thích ánh xạ đường dẫn trong mười lớp điều khiển của dự án. Cột quyền ghi lại điều kiện thực tế mà bộ chặn yêu cầu áp dụng, không phải điều kiện mong muốn.

### A.1. Nhóm xác thực — sáu điểm cuối

[TABLE Bảng A.1 - Các điểm cuối nhóm xác thực | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 1 | POST | /api/auth/register | Công khai | Đăng ký tài khoản, tạo người dùng vai trò khách hàng và hồ sơ khách hàng liên kết |
| 2 | POST | /api/auth/login | Công khai | Đăng nhập, trả token và thông tin người dùng |
| 3 | GET | /api/auth/me | Cần đăng nhập | Thông tin người dùng của phiên hiện tại |
| 4 | POST | /api/auth/logout | Cần đăng nhập | Xóa token hiện tại, trả mã 204 |
| 5 | PUT | /api/auth/me | Cần đăng nhập | Cập nhật họ tên, điện thoại, địa chỉ và đồng bộ sang hồ sơ khách hàng |
| 6 | PUT | /api/auth/me/password | Cần đăng nhập | Đổi mật khẩu có kiểm tra mật khẩu cũ |
[END]

### A.2. Nhóm sản phẩm — tám điểm cuối

[TABLE Bảng A.2 - Các điểm cuối nhóm sản phẩm | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 7 | GET | /api/products | Công khai | Danh sách sản phẩm; nhận tham số q, category, sort, order, page, size |
| 8 | GET | /api/products/categories | Công khai | Danh sách danh mục hiện có |
| 9 | GET | /api/products/low-stock | Công khai | Sản phẩm có tồn kho không vượt ngưỡng, mặc định 10 |
| 10 | GET | /api/products/{id} | Công khai | Chi tiết sản phẩm kèm điểm đánh giá trung bình |
| 11 | POST | /api/products | Quản trị | Tạo sản phẩm mới, trả mã 201 |
| 12 | PUT | /api/products/{id} | Quản trị | Cập nhật sản phẩm |
| 13 | PUT | /api/products/{id}/stock | Quản trị | Điều chỉnh tồn kho theo lượng tăng hoặc giảm |
| 14 | DELETE | /api/products/{id} | Quản trị | Xóa sản phẩm, trả mã 204 |
[END]

Chi tiết của điểm cuối số 7: nếu yêu cầu không truyền cả hai tham số trang và kích thước trang thì kết quả là một mảng sản phẩm; nếu truyền thì kết quả là một đối tượng gồm danh sách mặt hàng, tổng số dòng, chỉ số trang và kích thước trang. Kích thước trang bị chặn trên ở 200. Giá trị sắp xếp không được hỗ trợ dẫn tới lỗi yêu cầu không hợp lệ.

### A.3. Nhóm khách hàng — năm điểm cuối, toàn bộ yêu cầu quyền quản trị

[TABLE Bảng A.3 - Các điểm cuối nhóm khách hàng | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 15 | GET | /api/customers | Quản trị | Danh sách hồ sơ khách hàng, lọc theo từ khóa |
| 16 | GET | /api/customers/{id} | Quản trị | Chi tiết một hồ sơ khách hàng |
| 17 | POST | /api/customers | Quản trị | Thêm hồ sơ khách hàng |
| 18 | PUT | /api/customers/{id} | Quản trị | Cập nhật hồ sơ khách hàng |
| 19 | DELETE | /api/customers/{id} | Quản trị | Xóa hồ sơ khách hàng |
[END]

Nhóm này thao tác trên hồ sơ khách hàng dùng cho đơn hàng, không thao tác trên tài khoản đăng nhập. Hệ thống không có điểm cuối nào để liệt kê, khóa hay đặt lại mật khẩu cho tài khoản của người dùng khác.

### A.4. Nhóm đơn hàng — sáu điểm cuối

[TABLE Bảng A.4 - Các điểm cuối nhóm đơn hàng | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 20 | GET | /api/orders | Cần đăng nhập | Khách hàng chỉ nhận đơn của mình; quản trị viên nhận toàn bộ, có lọc trạng thái và phân trang |
| 21 | GET | /api/orders/{id} | Cần đăng nhập | Chi tiết đơn; khách hàng truy cập đơn của người khác nhận mã 404 |
| 22 | POST | /api/orders | Cần đăng nhập | Tạo đơn hàng, trả mã 201 |
| 23 | PUT | /api/orders/{id}/status | Quản trị | Đổi trạng thái và ghi thêm một dòng lịch sử |
| 24 | GET | /api/orders/{id}/timeline | Cần đăng nhập | Dòng thời gian trạng thái, sắp xếp tăng dần theo thời gian |
| 25 | DELETE | /api/orders/{id} | Quản trị | Xóa đơn hàng |
[END]

### A.5. Nhóm mã giảm giá — năm điểm cuối

[TABLE Bảng A.5 - Các điểm cuối nhóm mã giảm giá | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 26 | GET | /api/vouchers | Cần đăng nhập, không yêu cầu quyền quản trị | Danh sách mã giảm giá |
| 27 | GET | /api/vouchers/discount | Cần đăng nhập | Xem trước số tiền giảm theo mã và giá trị đơn, trả về cả tổng tiền sau giảm |
| 28 | POST | /api/vouchers | Quản trị | Tạo mã giảm giá |
| 29 | PUT | /api/vouchers/{id} | Quản trị | Cập nhật mã giảm giá |
| 30 | DELETE | /api/vouchers/{id} | Quản trị | Xóa mã giảm giá |
[END]

### A.6. Nhóm đánh giá — hai điểm cuối

[TABLE Bảng A.6 - Các điểm cuối nhóm đánh giá | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 31 | GET | /api/reviews | Công khai | Đánh giá của một sản phẩm, bắt buộc tham số mã sản phẩm, mới nhất trước |
| 32 | POST | /api/reviews | Cần đăng nhập, chỉ vai trò khách hàng | Tạo đánh giá, trả mã 201 |
[END]

### A.7. Nhóm bảng điều khiển — năm điểm cuối, toàn bộ yêu cầu quyền quản trị

[TABLE Bảng A.7 - Các điểm cuối nhóm bảng điều khiển | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 33 | GET | /api/dashboard/summary | Quản trị | Số liệu tổng hợp: doanh thu, doanh thu hôm nay, tổng đơn, đơn chờ, số sản phẩm tồn thấp, tổng sản phẩm, tổng khách hàng |
| 34 | GET | /api/dashboard/revenue-last-7-days | Quản trị | Bảy điểm doanh thu theo ngày, luôn đủ bảy điểm, loại đơn đã hủy |
| 35 | GET | /api/dashboard/top-products | Quản trị | Năm sản phẩm bán chạy nhất, tính bằng một truy vấn gộp nhóm |
| 36 | GET | /api/dashboard/orders-by-status | Quản trị | Số đơn theo từng trạng thái, luôn đủ năm trạng thái kể cả bằng 0 |
| 37 | GET | /api/dashboard/inventory-low | Quản trị | Sản phẩm có tồn kho không vượt ngưỡng 10 |
[END]

### A.8. Nhóm phân tích — năm điểm cuối, toàn bộ yêu cầu quyền quản trị

[TABLE Bảng A.8 - Các điểm cuối nhóm phân tích | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 38 | GET | /api/analytics/snapshot | Quản trị | Ảnh chụp kết quả phân tích mới nhất và số liệu tính trực tiếp từ cơ sở dữ liệu; tham số số ngày mặc định 7 |
| 39 | POST | /api/analytics/refresh | Quản trị | Tạo công việc phân tích chạy ở luồng nền, trả mã 202 kèm mã công việc; giới hạn một lần trong năm phút, vi phạm trả mã 429 |
| 40 | GET | /api/analytics/refresh/{id} | Quản trị | Trạng thái công việc phân tích để giao diện hỏi vòng |
| 41 | GET | /api/analytics/segments/{segment}/customers | Quản trị | Danh sách khách hàng thuộc một nhóm RFM, có phân trang, kích thước trang chặn trên ở 50 |
| 42 | GET | /api/analytics/export/csv | Quản trị | Xuất số liệu phân tích ra CSV có đánh dấu thứ tự byte, gồm hai khối doanh thu theo ngày và sản phẩm bán chạy |
[END]

Số ngày của phép tổng hợp dữ liệu bị kẹp trong khoảng từ 7 tới 90 ngày. Điểm cuối số 41 chuẩn hóa tên nhóm nên chấp nhận cả cách viết có dấu và không dấu.

### A.9. Nhóm trợ lý ảo — một điểm cuối

[TABLE Bảng A.9 - Điểm cuối nhóm trợ lý ảo | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 43 | GET | /api/assistant/chat | Công khai, có token thì trả lời cá nhân hóa | Nhận câu hỏi, trả về nội dung trả lời, danh sách sản phẩm liên quan, thông tin đơn hàng và các câu hỏi gợi ý |
[END]

### A.10. Nhóm xuất dữ liệu — ba điểm cuối, toàn bộ yêu cầu quyền quản trị

[TABLE Bảng A.10 - Các điểm cuối nhóm xuất dữ liệu | 1.0c,1.5c,4.4,2.2,5.9]
| Số | Phương thức | Đường dẫn | Quyền | Mô tả |
| --- | --- | --- | --- | --- |
| 44 | GET | /api/export/orders.csv | Quản trị | Xuất danh sách đơn hàng, mười hai cột |
| 45 | GET | /api/export/order-items.csv | Quản trị | Xuất danh sách dòng hàng, tám cột |
| 46 | GET | /api/export/products.csv | Quản trị | Xuất danh sách sản phẩm, bảy cột |
[END]

Cả ba điểm cuối đều thêm ba ký tự đánh dấu thứ tự byte ở đầu tệp và gửi tiêu đề gợi ý tên tệp để trình duyệt tải về thay vì hiển thị.

### A.11. Các đường dẫn có trong lớp gọi API của giao diện nhưng chưa có ở máy chủ

[TABLE Bảng A.11 - Các đường dẫn chưa được cài đặt ở máy chủ | 4.6,3.4,2.4,5.6]
| Hàm trong lớp gọi API | Đường dẫn | Có ở máy chủ | Được màn hình nào gọi |
| --- | --- | --- | --- |
| Lấy nhóm RFM | GET /api/analytics/rfm | Không | Không màn hình nào |
| Lấy nguy cơ rời bỏ | GET /api/analytics/churn | Không | Không màn hình nào |
| Lấy dự báo doanh thu | GET /api/analytics/forecast | Không | Không màn hình nào |
| Lấy dự báo nhu cầu | GET /api/analytics/demand | Không | Không màn hình nào |
| Lấy nhận xét tổng hợp | GET /api/analytics/insights | Không | Không màn hình nào |
| Lấy gợi ý sản phẩm | GET /api/analytics/recommend | Không | Trang chi tiết sản phẩm |
[END]

## Phụ lục B. Hướng dẫn chạy hệ thống trên máy cục bộ

### B.1. Yêu cầu môi trường

Cần có bộ phát triển Java phiên bản 21 trở lên, Apache Maven, MySQL, Node.js với trình quản lý gói npm, và một trình duyệt hiện đại. Phiên bản cụ thể đã dùng được ghi ở bảng 4.1 trong chương 4.

### B.2. Chuẩn bị cơ sở dữ liệu

Tạo một người dùng cơ sở dữ liệu và một cơ sở dữ liệu tên `dryfood`. Không cần tạo bảng, vì lớp cấu hình ánh xạ sẽ tự tạo cấu trúc bảng ở lần khởi động đầu tiên. Không cần nạp dữ liệu mẫu, vì lớp sinh dữ liệu sẽ tự chạy khi phát hiện bảng sản phẩm rỗng.

Thông tin kết nối được khai báo trong tệp cấu hình của máy chủ. Trong quá trình thực hiện khóa luận, nhóm không đưa thông tin đăng nhập vào bất kỳ tệp nào thuộc báo cáo; thông tin đăng nhập của môi trường phát triển được giữ trong một tệp cấu hình cục bộ đã được loại khỏi hệ thống quản lý phiên bản.

### B.3. Chạy ứng dụng máy chủ

Mở một cửa sổ dòng lệnh tại thư mục gốc của phần máy chủ và chạy lệnh Maven với mục tiêu khởi động ứng dụng Spring Boot. Lần chạy đầu tiên sẽ mất thêm thời gian để nạp dữ liệu mẫu; các lần sau khởi động nhanh hơn vì bước nạp dữ liệu được bỏ qua.

Sau khi khởi động, có thể kiểm tra ứng dụng đã sẵn sàng bằng cách gọi điểm cuối đọc danh sách sản phẩm và xem mã trạng thái trả về là 200.

### B.4. Chạy giao diện

Mở một cửa sổ dòng lệnh thứ hai tại thư mục gốc của phần giao diện, cài đặt phụ thuộc bằng npm, rồi chạy lệnh khởi động máy chủ phát triển. Máy chủ phát triển đọc cấu hình chuyển tiếp và gửi mọi yêu cầu bắt đầu bằng `/api` tới cổng của ứng dụng máy chủ.

Sau khi khởi động, mở trình duyệt tại địa chỉ của máy chủ phát triển giao diện. Đường dẫn gốc tự chuyển hướng: tài khoản quản trị vào khu quản trị, các trường hợp còn lại vào khu cửa hàng.

### B.5. Chạy kiểm thử

Bộ kiểm thử đơn vị có sẵn trong dự án chạy bằng lệnh Maven với mục tiêu kiểm thử tại thư mục gốc của phần máy chủ. Kết quả được in ra màn hình và đồng thời ghi vào các tệp báo cáo trong thư mục đầu ra của Maven.

Bộ kiểm thử tích hợp và kịch bản chụp ảnh giao diện do nhóm viết nằm trong thư mục tài liệu của khóa luận, không nằm trong mã nguồn dự án. Hai kịch bản này yêu cầu ứng dụng máy chủ và giao diện đang chạy. Kịch bản kiểm thử tích hợp đọc mật khẩu tài khoản quản trị từ một biến môi trường; nếu biến này không được đặt, nhóm kiểm thử quản trị sẽ được bỏ qua và phần còn lại vẫn chạy bình thường.

## Phụ lục C. Trích đoạn nguyên văn kết quả kiểm thử

### C.1. Kết quả kiểm thử đơn vị

Trích đoạn cuối của nhật ký chạy Maven, giữ nguyên định dạng gốc.

[CODE]
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.349 s -- in com.evomap.dryfood.service.analytics.AnalyticsValidatorTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.048 s -- in com.evomap.dryfood.service.analytics.ForecastEngineTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.017 s -- in com.evomap.dryfood.service.analytics.RfmRecencyTest
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.395 s -- in com.evomap.dryfood.service.OpenAiParseTest
[INFO] Tests run: 16, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  4.907 s
[ENDCODE]

### C.2. Kết quả kiểm thử tích hợp API

Bảng dưới đây liệt kê toàn bộ sáu mươi tám yêu cầu của lần chạy dùng cho báo cáo, theo đúng thứ tự thực hiện, kèm mã trạng thái nhận được.

[TABLE Bảng C.1 - Toàn bộ kết quả kiểm thử tích hợp API | 1.2c,1.8c,8.4,1.6c,2.5]
| Số | Phương thức | Đường dẫn | Mã nhận | Kỳ vọng |
| --- | --- | --- | --- | --- |
| 1 | POST | /api/auth/register | 201 | 201 |
| 2 | POST | /api/auth/register | 400 | 400 |
| 3 | POST | /api/auth/register | 400 | 400 |
| 4 | POST | /api/auth/login | 401 | 401 |
| 5 | POST | /api/auth/login | 200 | 200 |
| 6 | GET | /api/auth/me | 200 | 200 |
| 7 | GET | /api/auth/me | 401 | 401 |
| 8 | GET | /api/auth/me | 401 | 401 |
| 9 | GET | /api/products | 200 | 200 |
| 10 | GET | /api/products/categories | 200 | 200 |
| 11 | GET | /api/products?q=... | 200 | 200 |
| 12 | GET | /api/products?category=... | 200 | 200 |
| 13 | GET | /api/products?sort=price&order=asc&page=1&size=5 | 200 | 200 |
| 14 | GET | /api/products?sort=khong_ton_tai | 400 | 400 |
| 15 | GET | /api/products/1 | 200 | 200 |
| 16 | GET | /api/products/999999 | 404 | 404 |
| 17 | GET | /api/dashboard/summary | 401 | 401 |
| 18 | GET | /api/customers | 401 | 401 |
| 19 | POST | /api/products | 401 | 401 |
| 20 | DELETE | /api/products/1 | 401 | 401 |
| 21 | GET | /api/products?page=1&size=3 | 200 | 200 |
| 22 | POST | /api/orders | 201 | 201 |
| 23 | POST | /api/orders | 400 | 400 |
| 24 | POST | /api/orders | 400 | 400 |
| 25 | POST | /api/orders | 401 | 401 |
| 26 | GET | /api/orders | 200 | 200 |
| 27 | GET | /api/orders/1002 | 200 | 200 |
| 28 | GET | /api/orders/1002/timeline | 200 | 200 |
| 29 | GET | /api/products/162 | 200 | 200 |
| 30 | GET | /api/products/161 | 200 | 200 |
| 31 | GET | /api/vouchers | 200 | 200 |
| 32 | GET | /api/vouchers/discount?code=KHONGCO&orderTotal=200000 | 200 | 200 |
| 33 | POST | /api/vouchers | 401 | 401 |
| 34 | GET | /api/reviews?productId=162 | 200 | 200 |
| 35 | POST | /api/reviews | 201 | 201 |
| 36 | POST | /api/reviews | 400 | 400 |
| 37 | GET | /api/assistant/chat?q=phí giao hàng | 200 | 200 |
| 38 | GET | /api/assistant/chat?q= | 200 | 200 |
| 39 | GET | /api/assistant/chat?q=DH20261124095536058469 | 200 | 200 |
| 40 | POST | /api/auth/login | 200 | 200 |
| 41 | GET | /api/dashboard/summary | 200 | 200 |
| 42 | GET | /api/dashboard/revenue-last-7-days | 200 | 200 |
| 43 | GET | /api/dashboard/top-products | 200 | 200 |
| 44 | GET | /api/dashboard/orders-by-status | 200 | 200 |
| 45 | GET | /api/dashboard/inventory-low | 200 | 200 |
| 46 | GET | /api/customers | 200 | 200 |
| 47 | GET | /api/analytics/snapshot?days=30 | 200 | 200 |
| 48 | GET | /api/analytics/segments/VIP/customers | 200 | 200 |
| 49 | GET | /api/analytics/export/csv?days=7 | 200 | 200 |
| 50 | GET | /api/analytics/rfm | 500 | 500 |
| 51 | GET | /api/analytics/forecast?days=30 | 500 | 500 |
| 52 | GET | /api/analytics/demand | 500 | 500 |
| 53 | GET | /api/analytics/insights | 500 | 500 |
| 54 | GET | /api/analytics/recommend?productId=162 | 500 | 500 |
| 55 | GET | /api/export/orders.csv | 200 | 200 |
| 56 | GET | /api/export/order-items.csv | 200 | 200 |
| 57 | GET | /api/export/products.csv | 200 | 200 |
| 58 | POST | /api/products | 201 | 201 |
| 59 | POST | /api/products | 409 | 409 |
| 60 | PUT | /api/products/168 | 200 | 200 |
| 61 | PUT | /api/products/168/stock?delta=-5 | 200 | 200 |
| 62 | PUT | /api/products/168/stock?delta=-100 | 400 | 400 |
| 63 | DELETE | /api/products/168 | 204 | 204 |
| 64 | PUT | /api/orders/1002/status | 200 | 200 |
| 65 | PUT | /api/orders/1002/status | 400 | 400 |
| 66 | PUT | /api/orders/1002/status | 200 | 200 |
| 67 | POST | /api/auth/logout | 204 | 204 |
| 68 | GET | /api/auth/me | 401 | 401 |
[END]

Năm yêu cầu từ số 50 tới số 54 có kỳ vọng là lỗi máy chủ vì đó là các đường dẫn chưa được cài đặt. Nhóm đặt kỳ vọng lỗi một cách có chủ đích để ghi lại hiện trạng thay vì để bộ kiểm thử báo thất bại mà không có ghi chú.

### C.3. Danh sách ảnh chụp minh chứng

[TABLE Bảng C.2 - Danh sách ảnh chụp giao diện | 1.2c,6.4,7.0,2.9]
| Số | Tên tệp | Nội dung | Dùng ở hình |
| --- | --- | --- | --- |
| 1 | 01_store_home.png | Trang chủ khu cửa hàng | Hình 4.1 |
| 2 | 02_store_home_full.png | Trang chủ khu cửa hàng, chụp toàn trang | Không dùng |
| 3 | 03_store_search.png | Trang tìm kiếm và lọc sản phẩm | Hình 4.2 |
| 4 | 04_store_product_detail.png | Trang chi tiết sản phẩm | Hình 4.3 |
| 5 | 05_store_assistant.png | Khung trò chuyện với trợ lý ảo | Hình 4.12 |
| 6 | 06_login.png | Trang đăng nhập | Hình 4.10 |
| 7 | 07_register.png | Trang đăng ký | Hình 4.11 |
| 8 | 08_store_cart.png | Ngăn kéo giỏ hàng | Hình 4.4 |
| 9 | 09_store_checkout.png | Trang thanh toán | Hình 4.5 |
| 10 | 09b_store_order_success.png | Xác nhận đặt hàng thành công | Hình 4.6 |
| 11 | 10_store_my_orders.png | Danh sách đơn hàng của khách | Hình 4.7 |
| 12 | 10b_store_order_timeline.png | Chi tiết đơn kèm dòng thời gian | Hình 4.8 |
| 13 | 11_store_profile.png | Trang hồ sơ cá nhân | Hình 4.9 |
| 14 | 12_admin_dashboard.png | Trang tổng quan, chụp toàn trang | Không dùng |
| 15 | 12b_admin_dashboard_viewport.png | Trang tổng quan, chụp vùng nhìn thấy | Hình 4.13 |
| 16 | 13_admin_products.png | Màn hình quản lý sản phẩm | Hình 4.14 |
| 17 | 14_admin_customers.png | Màn hình quản lý khách hàng | Không dùng |
| 18 | 15_admin_orders.png | Màn hình quản lý đơn hàng | Hình 4.16 |
| 19 | 16_admin_vouchers.png | Màn hình quản lý mã giảm giá | Hình 4.17 |
| 20 | 17_admin_analytics.png | Màn hình phân tích dữ liệu | Hình 4.18 |
| 21 | 18_admin_product_form.png | Biểu mẫu thêm và sửa sản phẩm | Hình 4.15 |
[END]

Hai ảnh số 2 và số 14 được chụp nhưng không dùng trong báo cáo. Ảnh số 2 là phiên bản chụp toàn trang của trang chủ, trùng nội dung với ảnh số 1. Ảnh số 14 là phiên bản chụp toàn trang của trang tổng quan, có chiều cao vượt quá một trang giấy nên nhóm dùng ảnh số 15 thay thế.

### C.4. Ghi chú về dữ liệu thử và thao tác trên cơ sở dữ liệu phát triển

Trong quá trình chuẩn bị ảnh chụp, nhóm cần một biểu đồ doanh thu bảy ngày có dữ liệu ở cả bảy cột. Dữ liệu mô phỏng ban đầu rải đơn hàng trong khoảng một năm, nên bảy ngày gần nhất tính từ thời điểm chụp không có đơn nào và biểu đồ trống. Để có ảnh minh chứng phản ánh đúng khả năng hiển thị của biểu đồ, nhóm đã tạo thêm mười đơn hàng qua chính API của hệ thống, sau đó cập nhật trực tiếp cột thời điểm tạo của mười đơn này trong cơ sở dữ liệu phát triển để rải chúng ra bảy ngày.

Thao tác cập nhật trực tiếp cơ sở dữ liệu nêu trên chỉ tác động tới mười bản ghi thử trong cơ sở dữ liệu phát triển cục bộ. Nhóm ghi lại việc này vì nó là thao tác nằm ngoài luồng nghiệp vụ bình thường của hệ thống, và vì số liệu trên biểu đồ trong ảnh minh chứng phụ thuộc vào nó. Không có bản ghi nào thuộc dữ liệu thật bị tác động, và bản triển khai trên dịch vụ đám mây không được sử dụng trong suốt quá trình thực hiện khóa luận.

Ngoài ra, một số bản ghi thử do các lần chạy kiểm thử tạo ra có thể còn lại trong cơ sở dữ liệu phát triển, gồm tài khoản có tiền tố nhận dạng riêng và sản phẩm có mã hàng tiền tố riêng. Những bản ghi này không ảnh hưởng tới các kết luận của báo cáo vì chúng chỉ chiếm tỉ lệ rất nhỏ so với tổng số bản ghi.
