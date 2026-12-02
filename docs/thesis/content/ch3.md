# CHƯƠNG 3. PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG

Chương này trình bày kết quả phân tích và thiết kế hệ thống DryFood. Nội dung được tổ chức theo trình tự của một quy trình thiết kế: bắt đầu từ khảo sát yêu cầu, tiếp đó xác định tác nhân và mô tả hệ thống ở mức chức năng bằng sáu sơ đồ use case, rồi đi xuống mức tương tác bằng mười lăm kịch bản tuần tự, sau đó tổng hợp thành thiết kế dữ liệu và cuối cùng là thiết kế lớp. Mỗi sơ đồ trong chương đều được đối chiếu với mã nguồn thật của dự án; những chỗ mã nguồn chưa đáp ứng được yêu cầu thường gặp của một hệ thống thương mại điện tử đều được ghi rõ bằng nhãn `[CẦN XÁC NHẬN]` thay vì được mô tả như đã hoạt động.

## 3.1. Khảo sát yêu cầu

### 3.1.1. Yêu cầu chức năng

Yêu cầu chức năng được xác định bằng cách đối chiếu ba nguồn: mục tiêu của đề tài đã nêu ở chương 1, danh mục 46 điểm cuối API thật đọc từ các lớp điều khiển, và tập màn hình thật của giao diện đọc từ tệp định tuyến `App.jsx`. Mỗi yêu cầu dưới đây đều truy ngược được về ít nhất một điểm cuối API và một màn hình.

[TABLE Bảng 3.1 - Danh sách yêu cầu chức năng theo phân hệ | 1.4c,3.2,4.4,6.5]
| Mã | Phân hệ | Yêu cầu chức năng | Điểm cuối API tương ứng |
| --- | --- | --- | --- |
| F01 | Tài khoản | Đăng ký tài khoản bằng họ tên, email và mật khẩu | POST /api/auth/register |
| F02 | Tài khoản | Đăng nhập và nhận token phiên làm việc | POST /api/auth/login |
| F03 | Tài khoản | Đăng xuất, hủy token hiện tại | POST /api/auth/logout |
| F04 | Tài khoản | Xem thông tin cá nhân của phiên đang đăng nhập | GET /api/auth/me |
| F05 | Tài khoản | Cập nhật họ tên, điện thoại, địa chỉ | PUT /api/auth/me |
| F06 | Tài khoản | Đổi mật khẩu có kiểm tra mật khẩu cũ | PUT /api/auth/me/password |
| F07 | Sản phẩm | Xem danh sách sản phẩm, có phân trang tùy chọn | GET /api/products |
| F08 | Sản phẩm | Tìm kiếm theo từ khóa, lọc theo danh mục, sắp xếp theo tên, giá hoặc tồn kho | GET /api/products với q, category, sort, order |
| F09 | Sản phẩm | Xem danh sách danh mục hiện có | GET /api/products/categories |
| F10 | Sản phẩm | Xem chi tiết một sản phẩm kèm điểm đánh giá trung bình | GET /api/products/{id} |
| F11 | Sản phẩm | Xem danh sách sản phẩm sắp hết hàng theo ngưỡng | GET /api/products/low-stock |
| F12 | Giỏ hàng | Thêm sản phẩm vào giỏ, cộng dồn số lượng nếu đã có | Xử lý phía trình duyệt, khóa df_cart |
| F13 | Giỏ hàng | Cập nhật số lượng và xóa từng dòng khỏi giỏ | Xử lý phía trình duyệt |
| F14 | Đơn hàng | Đặt hàng với nhiều dòng hàng, ghi chú và phương thức thanh toán | POST /api/orders |
| F15 | Đơn hàng | Xem danh sách đơn của chính mình hoặc toàn bộ đơn nếu là quản trị viên | GET /api/orders |
| F16 | Đơn hàng | Xem chi tiết một đơn | GET /api/orders/{id} |
| F17 | Đơn hàng | Xem dòng thời gian trạng thái của một đơn | GET /api/orders/{id}/timeline |
| F18 | Đơn hàng | Cập nhật trạng thái đơn và ghi chú xử lý | PUT /api/orders/{id}/status |
| F19 | Khuyến mại | Xem danh sách mã giảm giá | GET /api/vouchers |
| F20 | Khuyến mại | Xem trước số tiền được giảm theo mã và giá trị đơn | GET /api/vouchers/discount |
| F21 | Khuyến mại | Tạo, sửa, xóa mã giảm giá | POST, PUT, DELETE /api/vouchers |
| F22 | Đánh giá | Gửi đánh giá cho sản phẩm đã mua | POST /api/reviews |
| F23 | Đánh giá | Xem đánh giá của một sản phẩm | GET /api/reviews |
| F24 | Khách hàng | Xem, tìm kiếm, tạo, sửa, xóa hồ sơ khách hàng | GET, POST, PUT, DELETE /api/customers |
| F25 | Bảng điều khiển | Xem số liệu tổng hợp: doanh thu, tổng đơn, đơn chờ, tồn kho thấp | GET /api/dashboard/summary |
| F26 | Bảng điều khiển | Xem doanh thu bảy ngày gần nhất | GET /api/dashboard/revenue-last-7-days |
| F27 | Bảng điều khiển | Xem năm sản phẩm bán chạy nhất | GET /api/dashboard/top-products |
| F28 | Bảng điều khiển | Xem số đơn theo từng trạng thái | GET /api/dashboard/orders-by-status |
| F29 | Bảng điều khiển | Xem danh sách sản phẩm tồn kho thấp | GET /api/dashboard/inventory-low |
| F30 | Phân tích | Xem ảnh chụp kết quả phân tích mới nhất theo số ngày | GET /api/analytics/snapshot |
| F31 | Phân tích | Yêu cầu chạy lại phân tích ở luồng nền | POST /api/analytics/refresh |
| F32 | Phân tích | Theo dõi trạng thái công việc phân tích | GET /api/analytics/refresh/{id} |
| F33 | Phân tích | Xem danh sách khách hàng thuộc một nhóm RFM | GET /api/analytics/segments/{segment}/customers |
| F34 | Phân tích | Xuất số liệu phân tích ra CSV | GET /api/analytics/export/csv |
| F35 | Xuất dữ liệu | Xuất danh sách đơn hàng ra CSV | GET /api/export/orders.csv |
| F36 | Xuất dữ liệu | Xuất danh sách dòng hàng ra CSV | GET /api/export/order-items.csv |
| F37 | Xuất dữ liệu | Xuất danh sách sản phẩm ra CSV | GET /api/export/products.csv |
| F38 | Trợ lý ảo | Gửi câu hỏi và nhận câu trả lời kèm gợi ý | GET /api/assistant/chat |
[END]

### 3.1.2. Yêu cầu phi chức năng

Yêu cầu phi chức năng được xác định từ hai nguồn: các ràng buộc kỹ thuật thể hiện trong tệp cấu hình và mã nguồn, và các mục tiêu chất lượng mà nhóm đặt ra khi thiết kế. Với mỗi yêu cầu, cột cuối của bảng ghi lại cách hệ thống hiện thực hóa hoặc cách nhóm kiểm chứng nó, để phân biệt rõ giữa yêu cầu đã được đáp ứng và yêu cầu chỉ được đặt ra.

[TABLE Bảng 3.2 - Danh sách yêu cầu phi chức năng | 1.4c,2.6,4.5,6.0]
| Mã | Yêu cầu phi chức năng | Cách hiện thực hóa trong hệ thống |
| --- | --- | --- |
| N01 | Mật khẩu không được lưu dạng văn bản thuần | Băm PBKDF2WithHmacSHA256, 120.000 vòng lặp, muối 16 byte cho mỗi người dùng |
| N02 | Phiên đăng nhập phải thu hồi được ngay | Token lưu bảng auth_tokens; đăng xuất xóa một token; đổi mật khẩu xóa toàn bộ token của người dùng |
| N03 | Phân quyền phải kiểm tra ở phía máy chủ, không chỉ ẩn nút trên giao diện | AuthInterceptor chặn theo phương thức và đường dẫn trước khi vào lớp điều khiển |
| N04 | Không được bán vượt tồn kho | Lớp dịch vụ đơn hàng đọc lại tồn kho từ cơ sở dữ liệu và từ chối đơn nếu thiếu hàng |
| N05 | Tổng tiền đơn hàng không được âm | Hàm tính giảm giá luôn trả giá trị nhỏ hơn hoặc bằng giá trị đơn; tổng tiền được chặn dưới ở 0 |
| N06 | Dữ liệu lịch sử của đơn phải giữ nguyên khi sản phẩm đổi tên hoặc đổi giá | Tên và đơn giá được sao chép vào bảng order_items tại thời điểm đặt |
| N07 | Mọi thay đổi trạng thái đơn phải để lại vết | Bảng order_status_history ghi trạng thái, ghi chú và thời điểm |
| N08 | Thao tác tạo đơn phải có tính nguyên tử | Phương thức tạo đơn được đánh dấu @Transactional |
| N09 | Không được để lộ thông tin đăng nhập trong mã nguồn và trong báo cáo | Khóa truy cập đọc từ biến môi trường; báo cáo không chứa mật khẩu hay khóa |
| N10 | Số liệu phân tích phải xuất phát từ cơ sở dữ liệu, không do mô hình ngôn ngữ tạo ra | Tầng luật tính trước; mô hình chỉ diễn đạt lại; bộ kiểm tra chéo loại kết quả lệch quá 50 phần trăm |
| N11 | Hệ thống phải chạy được khi không có khóa truy cập dịch vụ mô hình ngôn ngữ | Cờ bật tắt dựa trên biến môi trường; mọi lỗi mạng đều quay về câu trả lời của tầng luật |
| N12 | Danh sách dài phải được phân trang | Tham số page và size; size bị chặn trên ở 200; danh sách đơn dùng phân trang hai bước |
| N13 | Tránh truy vấn N+1 khi hiển thị danh sách kèm dữ liệu con | Truy vấn JOIN FETCH cho đơn hàng; truy vấn gộp nhóm duy nhất cho điểm đánh giá |
| N14 | Thời gian chờ của lời gọi dịch vụ ngoài phải có giới hạn | HttpClient đặt connectTimeout 10 giây; trợ lý ảo đặt thêm hạn cho toàn bộ yêu cầu |
| N15 | Giao diện phải dùng được trên màn hình phổ thông | Lưới sản phẩm và bảng quản trị dùng bố cục co giãn; kiểm chứng qua ảnh chụp ở chương 4 |
| N16 | Hệ thống phải chạy được trên máy cục bộ không cần dịch vụ đám mây | Cấu hình MySQL cục bộ, máy chủ nhúng, giao diện chạy bằng máy chủ phát triển |
[END]

Hai yêu cầu N12 và N13 đáng được nêu riêng vì chúng là kết quả của việc sửa lỗi thực tế chứ không phải ràng buộc đặt ra từ đầu. Trong phiên bản đầu, danh sách đơn hàng được nạp toàn bộ vào bộ nhớ rồi mới cắt trang, và điểm đánh giá được tính bằng một truy vấn cho mỗi sản phẩm; cả hai cách đều gây chậm rõ rệt khi dữ liệu mô phỏng vượt một nghìn đơn. Mã nguồn hiện tại đã chuyển sang phân trang hai bước và truy vấn gộp nhóm, và chú thích trong mã còn ghi lại lý do thay đổi.

## 3.2. Tác nhân và sơ đồ use case tổng quát

### 3.2.1. Xác định tác nhân

Tác nhân của hệ thống được xác định trực tiếp từ mô hình quyền: hệ thống chỉ có hai giá trị vai trò trong kiểu liệt kê `User.Role` là `ADMIN` và `CUSTOMER`, cộng thêm trạng thái không có phiên đăng nhập. Ba trạng thái này tạo ra ba tác nhân.

[TABLE Bảng 3.3 - Danh sách tác nhân của hệ thống | 2.6,3.4,4.0,5.5]
| Tác nhân | Cơ sở trong mã nguồn | Phạm vi được phép | Ghi chú |
| --- | --- | --- | --- |
| Khách vãng lai | Không có token trong yêu cầu | Đăng ký, đăng nhập, đọc sản phẩm, đọc đánh giá, trò chuyện với trợ lý ảo | Không có giỏ hàng lưu phía máy chủ nên không đặt được hàng |
| Khách hàng | Vai trò CUSTOMER trong bảng users | Toàn bộ quyền của khách vãng lai, thêm quyền đặt hàng, xem đơn của mình, đánh giá sản phẩm đã mua, cập nhật hồ sơ, đổi mật khẩu | Mã khách hàng trong yêu cầu đặt hàng bị ép về đúng hồ sơ gắn với tài khoản |
| Quản trị viên | Vai trò ADMIN trong bảng users | Toàn bộ quyền của khách hàng, thêm quyền quản lý khách hàng, sản phẩm, đơn hàng, mã giảm giá, bảng điều khiển, phân tích, xuất CSV | Quyền quản trị kiểm tra ở bộ chặn yêu cầu và kiểm tra lại ở một số lớp điều khiển |
[END]

Nhóm không đưa vào bảng trên bất kỳ tác nhân nào không tồn tại trong mã nguồn. Cụ thể, hệ thống không có vai trò người giao hàng, không có vai trò nhân viên kho, không có vai trò nhân viên chăm sóc khách hàng và không có tác nhân hệ thống bên ngoài nào ngoài dịch vụ mô hình ngôn ngữ. `[CẦN XÁC NHẬN: hệ thống chỉ có hai vai trò CUSTOMER và ADMIN; các vai trò vận hành khác chưa được xây dựng]`

Một chi tiết cần nêu để tránh nhầm lẫn khi đọc các sơ đồ: quản trị viên trong hệ thống cũng là một người dùng có hồ sơ khách hàng, nên về mặt kỹ thuật quản trị viên có thể đặt hàng như khách. Tuy nhiên giao diện không mở luồng mua hàng cho tài khoản quản trị, và nhóm không đưa quan hệ kế thừa giữa hai tác nhân vào sơ đồ vì cách biểu diễn đó tạo ra đường nối dài cắt qua toàn bộ hình, làm giảm khả năng đọc.

### 3.2.2. Sơ đồ use case tổng quát

Sơ đồ use case tổng quát trình bày toàn bộ chức năng của hệ thống trên một hình duy nhất, chia thành hai cột: cột trái là các ca sử dụng mà khách hàng và khách vãng lai thực hiện, cột phải là các ca sử dụng chỉ quản trị viên thực hiện. Sơ đồ tổng quát cố ý không vẽ các quan hệ `«include»` và `«extend»`, vì ở mức tổng quát những quan hệ này làm hình rối mà không thêm thông tin; chúng được trình bày ở các sơ đồ phân hệ từ hình 3.2 tới hình 3.6.

[FIG:diagrams/out/uc_01_tong_quat.png|Hình 3.1 - Sơ đồ use case tổng quát của hệ thống|13.5|9.5]

Sơ đồ gồm mười ca sử dụng phía khách hàng và bảy ca sử dụng phía quản trị viên. Ba tác nhân được bố trí ở hai bên: khách hàng và khách vãng lai ở bên trái, quản trị viên ở bên phải. Mỗi tác nhân có một đường trục dọc riêng đặt ngoài khung hệ thống, và các đường nối ngang từ trục tới từng ca sử dụng, nhờ đó các đường nối không cắt qua hình elip của ca sử dụng khác.

## 3.3. Đặc tả use case theo phân hệ

Sáu sơ đồ use case phân hệ được xây dựng theo cách chia chức năng thành năm nhóm có ranh giới rõ ràng: nhóm tài khoản, nhóm sản phẩm và đặt hàng, nhóm quản trị, nhóm thống kê và phân tích, và nhóm trợ lý ảo. Cách chia này phản ánh cách mã nguồn tổ chức các lớp điều khiển, và cũng phản ánh cách giao diện tổ chức các màn hình.

### 3.3.1. Phân hệ tài khoản

Phân hệ tài khoản tập trung năm ca sử dụng liên quan tới danh tính người dùng. Sơ đồ ở hình 3.2 thể hiện hai quan hệ `«include»` có ý nghĩa quan trọng về mặt thiết kế: đăng nhập luôn bao gồm việc kiểm tra phiên, và kiểm tra phiên luôn bao gồm việc phân quyền theo vai trò. Hai quan hệ này phản ánh đúng thứ tự xử lý trong bộ chặn yêu cầu: mọi yêu cầu cần xác thực đều phải tra token trước, rồi mới xét tới vai trò.

[FIG:diagrams/out/uc_02_tai_khoan.png|Hình 3.2 - Sơ đồ use case phân hệ tài khoản|13.5|9.5]

Bảng 3.4 đặc tả ca sử dụng đăng ký tài khoản, ca sử dụng có nhiều ràng buộc nghiệp vụ nhất trong phân hệ này.

[TABLE Bảng 3.4 - Đặc tả use case Đăng ký tài khoản | 4.0,11.5]
| Hạng mục | Nội dung |
| --- | --- |
| Mã và tên | UC02.1 - Đăng ký tài khoản |
| Tác nhân | Khách vãng lai |
| Mục đích | Tạo tài khoản để có thể đặt hàng và theo dõi đơn |
| Tiền điều kiện | Người dùng chưa có phiên đăng nhập và chưa có tài khoản với email định dùng |
| Hậu điều kiện | Một bản ghi users vai trò CUSTOMER được tạo, một bản ghi customers liên kết được tạo nếu chưa có, một token bảy ngày được cấp, người dùng được đưa vào trạng thái đã đăng nhập |
| Luồng chính | 1. Người dùng mở trang đăng ký và nhập họ tên, email, mật khẩu. 2. Hệ thống kiểm tra ràng buộc dữ liệu đầu vào. 3. Hệ thống kiểm tra email chưa được dùng. 4. Hệ thống sinh muối 16 byte và băm mật khẩu. 5. Hệ thống lưu tài khoản và hồ sơ khách hàng. 6. Hệ thống sinh token và lưu với hạn bảy ngày. 7. Hệ thống trả mã 201 kèm token và thông tin người dùng. 8. Giao diện lưu token và chuyển về trang chủ |
| Luồng thay thế | 3a. Email đã tồn tại: hệ thống trả mã 400 kèm thông điệp email đã được sử dụng, không tạo bản ghi nào. 2a. Dữ liệu vi phạm ràng buộc kiểm tra: hệ thống trả mã 400 kèm tên trường vi phạm |
| Ngoại lệ | Lỗi cơ sở dữ liệu khi ghi: hệ thống trả mã 409 nếu vi phạm ràng buộc duy nhất, hoặc mã 500 nếu lỗi khác |
| Quy tắc nghiệp vụ | Mật khẩu phải có ít nhất sáu ký tự theo kiểm tra trong lớp dịch vụ; email là duy nhất trên toàn hệ thống; vai trò mặc định luôn là CUSTOMER, không có cách nào tự đăng ký quyền quản trị |
[END]

Ca sử dụng đăng nhập và đăng xuất có đặc tả ngắn hơn. Đăng nhập kiểm tra sự tồn tại của tài khoản trước, sau đó so khớp mật khẩu bằng hàm băm; hai trường hợp thất bại đều trả về cùng một thông điệp để không tiết lộ email nào đã tồn tại trong hệ thống. Đăng xuất xóa đúng token đang dùng và trả mã 204 không kèm nội dung, nên các phiên ở thiết bị khác vẫn còn hiệu lực.

### 3.3.2. Phân hệ sản phẩm, giỏ hàng và đặt hàng

Đây là phân hệ có nhiều ca sử dụng nhất và cũng là phân hệ chứa phần lớn logic nghiệp vụ của hệ thống. Sơ đồ ở hình 3.3 thể hiện bảy ca sử dụng phía khách hàng cùng hai ca sử dụng được bao gồm trong quá trình đặt hàng.

[FIG:diagrams/out/uc_03_san_pham_giohang.png|Hình 3.3 - Sơ đồ use case phân hệ sản phẩm, giỏ hàng và đặt hàng|13.5|9.5]

Việc xác định đúng loại quan hệ giữa các ca sử dụng ở hình này cần đối chiếu với mã nguồn. Quan hệ `«include»` từ đặt hàng tới áp dụng mã giảm giá được chọn vì việc tính giảm giá luôn được thực hiện trong phương thức tạo đơn, kể cả khi mã giảm giá rỗng; khi không có mã, hàm tính giảm giá trả về 0 chứ không bỏ qua bước này. Quan hệ `«include»` từ đặt hàng tới chọn phương thức thanh toán cũng bắt buộc vì trường phương thức thanh toán luôn được gán giá trị, mặc định là thanh toán khi nhận hàng nếu phía giao diện không gửi lên.

Ngược lại, quan hệ `«extend»` từ thêm vào giỏ hàng tới xem chi tiết sản phẩm được chọn vì khách chỉ có thể thêm vào giỏ từ trang chi tiết, nhưng việc xem chi tiết không nhất thiết dẫn tới thêm vào giỏ. Tương tự, đánh giá sản phẩm là một phần mở rộng tùy chọn của việc xem lịch sử đơn hàng: khách chỉ đánh giá được từ ngữ cảnh một đơn đã giao, nhưng phần lớn lần xem lịch sử không dẫn tới đánh giá.

Ca sử dụng đặt hàng là ca sử dụng phức tạp nhất của toàn hệ thống nên được đặc tả đầy đủ ở bảng 3.5.

[TABLE Bảng 3.5 - Đặc tả use case Đặt hàng | 4.0,11.5]
| Hạng mục | Nội dung |
| --- | --- |
| Mã và tên | UC03.4 - Đặt hàng |
| Tác nhân | Khách hàng |
| Mục đích | Chuyển giỏ hàng phía trình duyệt thành một đơn hàng được ghi nhận trong cơ sở dữ liệu |
| Tiền điều kiện | Người dùng đã đăng nhập với vai trò CUSTOMER; giỏ hàng có ít nhất một dòng |
| Hậu điều kiện | Một đơn hàng được tạo với trạng thái PENDING, tồn kho của từng sản phẩm bị trừ, số lượt dùng của mã giảm giá tăng nếu có áp dụng, một dòng lịch sử trạng thái được ghi, giỏ hàng phía trình duyệt được xóa |
| Luồng chính | 1. Khách mở trang thanh toán, chọn phương thức thanh toán, nhập ghi chú và mã giảm giá nếu có. 2. Giao diện gửi yêu cầu tạo đơn kèm token. 3. Bộ chặn xác thực token và gắn thông tin người dùng vào yêu cầu. 4. Lớp điều khiển ép mã khách hàng về đúng hồ sơ gắn với tài khoản. 5. Lớp dịch vụ duyệt từng dòng hàng: tìm sản phẩm, kiểm tra số lượng dương, kiểm tra tồn kho đủ, trừ tồn kho, cộng dồn thành tiền. 6. Lớp dịch vụ tra mã giảm giá nếu có, kiểm tra hiệu lực và tính số tiền giảm. 7. Lớp dịch vụ lưu đơn và các dòng hàng. 8. Lớp dịch vụ ghi dòng lịch sử trạng thái PENDING. 9. Hệ thống trả mã 201 kèm chi tiết đơn |
| Luồng thay thế | 5a. Số lượng nhỏ hơn hoặc bằng 0: hệ thống trả mã 400. 5b. Tồn kho không đủ: hệ thống trả mã 400 kèm tên sản phẩm và số lượng còn lại. 6a. Mã giảm giá không tồn tại, hết hạn, hết lượt hoặc chưa đạt giá trị đơn tối thiểu: số tiền giảm bằng 0, đơn vẫn được tạo |
| Ngoại lệ | 3a. Token thiếu hoặc hết hạn: hệ thống trả mã 401, không có bản ghi nào được tạo. 5c. Sản phẩm không tồn tại: hệ thống trả mã 404. Lỗi giữa chừng khi trừ tồn kho: toàn bộ giao dịch được hoàn tác do phương thức có @Transactional |
| Quy tắc nghiệp vụ | Tồn kho bị trừ ngay khi tạo đơn, không chờ duyệt; tổng tiền sau giảm giá không được âm; mỗi đơn phải có ít nhất một dòng hàng; phương thức thanh toán chỉ nhận hai giá trị COD và TRANSFER |
[END]

Một quy tắc nghiệp vụ cần nêu rõ vì nó ảnh hưởng tới cách đọc các số liệu ở chương 4: tồn kho bị trừ ngay khi đơn được tạo. Điều này có nghĩa là một đơn đang ở trạng thái chờ xử lý vẫn đã giữ hàng. Hệ quả là nếu một đơn bị hủy, tồn kho phải được hoàn lại; mã nguồn hiện tại có hàm hoàn kho được gọi trong nhánh hủy đơn, và chi tiết này được trình bày ở mục 3.4.8.

### 3.3.3. Phân hệ quản trị

Phân hệ quản trị tập trung các chức năng mà quản trị viên dùng để vận hành cửa hàng. Sơ đồ ở hình 3.4 thể hiện bảy ca sử dụng cấp một và bốn ca sử dụng được bao gồm.

[FIG:diagrams/out/uc_04_quan_tri.png|Hình 3.4 - Sơ đồ use case phân hệ quản trị|13.5|9.5]

Bốn quan hệ `«include»` trong hình phản ánh việc các chức năng con không thể tách rời khỏi chức năng cha: quản lý đơn hàng luôn bao gồm duyệt đơn theo trạng thái và tìm đơn theo mã, vì hai thao tác này là cách duy nhất để chọn ra đơn cần xử lý; quản lý sản phẩm luôn bao gồm thêm sửa xóa sản phẩm và cập nhật tồn kho, vì không có thao tác quản lý sản phẩm nào khác ngoài hai nhóm này.

Ca sử dụng quản lý hồ sơ khách hàng cần được hiểu đúng phạm vi. Chức năng này thao tác trên bản ghi khách hàng dùng cho đơn hàng, gồm tên, email, điện thoại và địa chỉ, thông qua các điểm cuối thuộc đường dẫn quản lý khách hàng. Chức năng này không thao tác trên tài khoản đăng nhập: không có danh sách tài khoản, không có chức năng khóa tài khoản, không có chức năng đặt lại mật khẩu cho người dùng khác. `[CẦN XÁC NHẬN: chưa có chức năng quản lý tài khoản đăng nhập; trang quản trị khách hàng chỉ làm việc với hồ sơ khách hàng]`

### 3.3.4. Phân hệ thống kê và phân tích

Sơ đồ ở hình 3.5 là sơ đồ duy nhất trong báo cáo được bố trí thành ba lớp theo chiều dọc: lớp trên là các chức năng xem số liệu, lớp dưới bên trái là ca sử dụng chạy phân tích, và lớp dưới bên phải là bốn kết quả phân tích mà ca sử dụng đó tạo ra. Cách bố trí này giúp thể hiện rằng bốn kết quả phân tích không phải là bốn chức năng độc lập mà là bốn thành phần của cùng một lần chạy.

[FIG:diagrams/out/uc_05_thong_ke_ai.png|Hình 3.5 - Sơ đồ use case phân hệ thống kê và phân tích|13.5|9.5]

Bảng 3.6 đặc tả ca sử dụng chạy phân tích, trong đó có một điểm quan trọng về mặt thiết kế: kết quả phân tích luôn được tạo ra dù dịch vụ mô hình ngôn ngữ có hoạt động hay không, và trường nguồn của kết quả cho biết kết quả đến từ đường nào.

[TABLE Bảng 3.6 - Đặc tả use case Chạy phân tích và dự báo | 4.0,11.5]
| Hạng mục | Nội dung |
| --- | --- |
| Mã và tên | UC05.6 - Chạy phân tích và dự báo |
| Tác nhân | Quản trị viên |
| Mục đích | Tính lại toàn bộ số liệu phân tích trên dữ liệu đơn hàng hiện có và lưu lại một ảnh chụp kết quả |
| Tiền điều kiện | Người dùng có vai trò ADMIN; lần chạy trước đã cách đây hơn năm phút |
| Hậu điều kiện | Một bản ghi công việc ở trạng thái hoàn tất, một ảnh chụp kết quả gồm các phần tổng quan, chỉ số, dự báo doanh thu, dự báo nhu cầu, nhóm RFM, nguy cơ rời bỏ, bất thường và khuyến nghị |
| Luồng chính | 1. Quản trị viên bấm chạy phân tích và chọn số ngày của kỳ. 2. Lớp điều khiển kiểm tra thời điểm lần chạy trước. 3. Lớp điều khiển tạo bản ghi công việc trạng thái chờ và trả mã 202 kèm mã công việc. 4. Luồng nền tính dữ liệu tổng hợp từ cơ sở dữ liệu. 5. Luồng nền chạy công cụ dự báo bằng Java để có mốc đối chứng. 6. Nếu có khóa truy cập, luồng nền gọi dịch vụ mô hình ngôn ngữ với số liệu đã tính. 7. Luồng nền kiểm tra chéo kết quả của mô hình với mốc Java và với cơ sở dữ liệu. 8. Luồng nền lưu ảnh chụp kết quả và đánh dấu công việc hoàn tất. 9. Giao diện hỏi trạng thái công việc theo chu kỳ hai giây tới khi xong, rồi tải ảnh chụp mới nhất |
| Luồng thay thế | 2a. Lần chạy trước chưa đủ năm phút: lớp điều khiển trả mã 429 và không tạo công việc mới. 6a. Không có khóa truy cập, dịch vụ lỗi hoặc quá hạn mức: luồng nền dùng toàn bộ kết quả tính bằng Java và ghi nguồn là dự phòng kèm lý do. 7a. Kiểm tra chéo thất bại: luồng nền thử lại một lần, nếu vẫn thất bại thì dùng kết quả Java và ghi lý do |
| Ngoại lệ | Lỗi không lường trước trong luồng nền: công việc được đánh dấu thất bại và lý do được ghi vào cột lỗi |
| Quy tắc nghiệp vụ | Khoảng cách tối thiểu giữa hai lần chạy là năm phút; kết quả dự báo của mô hình lệch quá 50 phần trăm so với mốc Java bị loại; tổng số khách trong kết quả phải khớp số đếm từ cơ sở dữ liệu |
[END]

Bảng 3.7 ghi lại các ngưỡng phân nhóm khách hàng đang dùng trong mã nguồn. Bảng này được đặt ở đây vì các ngưỡng là một phần của đặc tả chức năng, không phải chi tiết cài đặt; người đọc cần biết ngưỡng để hiểu ý nghĩa các nhóm xuất hiện trong ảnh chụp kết quả ở chương 4.

[TABLE Bảng 3.7 - Ngưỡng phân nhóm khách hàng theo mô hình RFM | 1.6c,6.4,7.5]
| Thứ tự xét | Điều kiện | Nhóm được gán |
| --- | --- | --- |
| 1 | Chưa có đơn hàng nào | Rời bỏ |
| 2 | Số đơn từ 4, tổng chi từ 150.000 đồng, mua gần nhất trong 15 ngày | VIP |
| 3 | Số đơn từ 2, tổng chi từ 50.000 đồng, mua gần nhất trong 45 ngày | Trung thành |
| 4 | Đúng 1 đơn, mua gần nhất trong 30 ngày | Mới |
| 5 | Lần mua gần nhất cách đây hơn 90 ngày | Rời bỏ |
| 6 | Lần mua gần nhất cách đây hơn 45 ngày, hoặc chỉ có đúng 1 đơn | Có nguy cơ |
| 7 | Các trường hợp còn lại | Trung thành |
[END]

Cách phân nhóm bằng ngưỡng tuyệt đối với thứ tự ưu tiên như bảng trên có ba hệ quả cần nêu trung thực. Thứ nhất, nhóm Trung thành xuất hiện ở hai quy tắc khác nhau, một quy tắc chặt và một quy tắc là phần còn lại, nên cùng một nhãn có thể bao gồm những khách hàng rất khác nhau về giá trị. Thứ hai, các ngưỡng về số đơn và tổng chi được chọn cố định, không hiệu chỉnh theo dữ liệu, nên khi quy mô đơn hàng thay đổi thì tỉ lệ khách hàng rơi vào từng nhóm sẽ thay đổi theo. Thứ ba, khách hàng chưa có đơn bị xếp vào nhóm Rời bỏ dù trên thực tế họ có thể là khách mới chưa mua lần nào, điều này có thể làm sai lệch cách hiểu về nhóm này.

### 3.3.5. Phân hệ trợ lý ảo

Sơ đồ ở hình 3.6 thể hiện cấu trúc hai tầng của trợ lý ảo. Chỉ có một ca sử dụng cấp một là gửi câu hỏi, và năm ca sử dụng phía bên phải thể hiện các nhánh xử lý bên trong.

[FIG:diagrams/out/uc_06_tro_ly_ao.png|Hình 3.6 - Sơ đồ use case phân hệ trợ lý ảo|13.5|9.5]

Việc gán loại quan hệ ở hình này là điểm dễ sai nhất trong toàn bộ sáu sơ đồ use case, nên cần giải thích rõ. Quan hệ `«include»` được gán cho bộ luật câu hỏi thường gặp vì mọi câu hỏi có nội dung đều đi qua bước so khớp từ khóa, kể cả khi sau đó câu hỏi được xử lý tiếp bằng nhánh tra cứu đơn hoặc nhánh tìm sản phẩm. Bốn nhánh còn lại được gán `«extend»` vì chúng chỉ xảy ra trong điều kiện cụ thể: tra cứu đơn chỉ xảy ra khi câu hỏi chứa một dãy số đủ dài và người hỏi đã đăng nhập; tìm sản phẩm chỉ xảy ra khi không khớp câu hỏi thường gặp và câu hỏi còn lại từ khóa có nghĩa sau khi loại từ dừng; gọi mô hình ngôn ngữ chỉ xảy ra khi có khóa truy cập; trả lời dự phòng chỉ xảy ra khi mô hình ngôn ngữ lỗi hoặc không có khóa.

Ca sử dụng gửi câu hỏi không yêu cầu đăng nhập, và đây là quyết định thiết kế có chủ đích: khách vãng lai cần hỏi về chính sách giao hàng trước khi quyết định mua. Tuy nhiên nhánh tra cứu đơn hàng bên trong lại yêu cầu đăng nhập, vì nó trả về thông tin đơn của một khách hàng cụ thể.

## 3.4. Thiết kế tương tác bằng sơ đồ tuần tự

Mục này trình bày mười lăm kịch bản tuần tự, mỗi kịch bản tương ứng một luồng chức năng đã đặc tả ở mục 3.3, được đối chiếu lại với mã nguồn của đúng luồng đó, kể cả thứ tự lời gọi, điều kiện rẽ nhánh và mã trạng thái HTTP trả về trong từng nhánh.

Ba quy ước được áp dụng thống nhất: mỗi sơ đồ đánh số thứ tự tự động cho từng thông điệp để tiện tham chiếu; khung điều kiện chỉ dùng hai dạng là rẽ nhánh hai nhánh và khung tùy chọn; các lớp tham gia được ghi bằng tên lớp hoặc tên tệp thật trong mã nguồn để người đọc mở đúng tệp khi cần đối chiếu.

### 3.4.1. Đăng ký tài khoản

Điểm đáng chú ý ở hình 3.7 là thứ tự hai bước kiểm tra: ràng buộc dữ liệu đầu vào được kiểm tra trước ở lớp điều khiển, sau đó mới kiểm tra sự tồn tại của email ở lớp dịch vụ, nhờ đó tránh truy vấn cơ sở dữ liệu cho những yêu cầu rõ ràng không hợp lệ. Bước sinh token nằm trong cùng giao dịch với bước tạo tài khoản, nên nếu sinh token thất bại thì tài khoản cũng không được tạo.

[FIG:diagrams/src/out/seq_01_dang_ky.png|Hình 3.7 - Sơ đồ tuần tự: Đăng ký tài khoản|13.5|13.5]

### 3.4.2. Đăng nhập

Hai nhánh thất bại ở hình 3.8 — không tìm thấy tài khoản và sai mật khẩu — trả về cùng một mã trạng thái và cùng một thông điệp, nhằm tránh việc kẻ tấn công dùng phản hồi của hệ thống để dò xem một địa chỉ thư điện tử có tồn tại hay không. Sau khi đăng nhập thành công, giao diện lưu token và thông tin người dùng vào bộ nhớ trình duyệt; token là thứ duy nhất được dùng để chứng minh danh tính khi gọi các điểm cuối cần xác thực.

[FIG:diagrams/src/out/seq_02_dang_nhap.png|Hình 3.8 - Sơ đồ tuần tự: Đăng nhập|13.5|13.5]

### 3.4.3. Tìm kiếm và lọc sản phẩm

Lớp dịch vụ ở hình 3.9 trả về hai kiểu kết quả tùy tham số: nếu yêu cầu có cả tham số trang và kích thước trang thì trả về bản ghi gồm danh sách mặt hàng kèm tổng số dòng, ngược lại trả về mảng sản phẩm. Cách thiết kế này cho phép cùng một điểm cuối phục vụ cả màn hình danh sách có phân trang và các chỗ cần lấy toàn bộ danh sách. Kích thước trang bị chặn trên ở 200, và giá trị sắp xếp không hỗ trợ dẫn tới lỗi yêu cầu không hợp lệ thay vì bị bỏ qua âm thầm.

[FIG:diagrams/src/out/seq_03_tim_kiem.png|Hình 3.9 - Sơ đồ tuần tự: Tìm kiếm và lọc sản phẩm|13.5|13.5]

### 3.4.4. Thêm sản phẩm vào giỏ hàng

Hình 3.10 là sơ đồ duy nhất trong chương không có lớp máy chủ tham gia, phản ánh đúng thiết kế: cơ sở dữ liệu không có bảng giỏ hàng. Khi thêm một sản phẩm đã có trong giỏ, số lượng được cộng dồn rồi chặn trên bằng số lượng tồn đọc được tại thời điểm thêm; số lượng tồn ghi trong từng dòng giỏ có thể đã lạc hậu so với cơ sở dữ liệu nếu người khác mua trước, và trường hợp này được xử lý ở phía máy chủ khi tạo đơn.

[FIG:diagrams/src/out/seq_04_gio_hang.png|Hình 3.10 - Sơ đồ tuần tự: Thêm sản phẩm vào giỏ hàng|13.5|13.5]

### 3.4.5. Đặt hàng

Hình 3.11 có nhiều tham gia nhất và thể hiện nhiều quy tắc nghiệp vụ nhất; bộ chặn xác thực xuất hiện thành một lớp riêng vì đây là nơi quyết định yêu cầu có được đi tiếp hay không. Việc trừ tồn kho diễn ra bên trong vòng lặp duyệt từng dòng hàng, ngay sau khi kiểm tra đủ hàng cho dòng đó, và kết hợp với đánh dấu giao dịch ở lớp dịch vụ để bảo đảm nếu một dòng thứ ba không đủ hàng thì hai dòng trước cũng được hoàn lại. Việc tăng số lượt dùng mã giảm giá nằm cùng giao dịch với việc tạo đơn, nên mã không bị trừ lượt cho một đơn không được tạo thành công.

[FIG:diagrams/src/out/seq_05_dat_hang.png|Hình 3.11 - Sơ đồ tuần tự: Đặt hàng|13.5|13.5]

Khi yêu cầu đến từ một tài khoản khách hàng, lớp điều khiển tạo một đối tượng yêu cầu mới với mã khách hàng lấy từ phiên đăng nhập và bỏ qua mã khách hàng do phía giao diện gửi lên, nhờ đó một khách hàng không thể tạo đơn gán cho người khác bằng cách sửa yêu cầu.

### 3.4.6. Xem lịch sử đơn hàng và dòng thời gian trạng thái

Ở hình 3.12, nhánh rẽ quan trọng nhất nằm ở lớp điều khiển, nơi vai trò người dùng quyết định phạm vi dữ liệu trả về: khách hàng chỉ thấy đơn của chính mình, quản trị viên thấy toàn bộ đơn có phân trang. Trường hợp khách truy cập đơn không thuộc về mình, hệ thống trả về mã 404 chứ không phải 403, vì lớp dịch vụ tìm đơn theo điều kiện thuộc về khách đang đăng nhập và ném ngoại lệ không tìm thấy khi không khớp; cách làm này không tiết lộ một mã đơn cụ thể có tồn tại trên hệ thống hay không.

[FIG:diagrams/src/out/seq_06_lich_su_don.png|Hình 3.12 - Sơ đồ tuần tự: Xem lịch sử đơn hàng và dòng thời gian trạng thái|13.5|13.5]

Dòng thời gian được đọc từ bảng lịch sử trạng thái chứ không suy ra từ trạng thái hiện tại của đơn, nên một đơn đã đi qua nhiều trạng thái sẽ hiển thị đủ các mốc kèm ghi chú và thời điểm của từng lần chuyển.

### 3.4.7. Cập nhật hồ sơ và đổi mật khẩu

Hình 3.13 gộp hai thao tác cùng nằm trên màn hình hồ sơ. Thao tác cập nhật hồ sơ ghi vào hai bảng: bảng người dùng giữ họ tên, điện thoại và địa chỉ dùng cho đăng nhập; bảng khách hàng giữ bản sao dùng cho đơn hàng. Ba điều kiện của thao tác đổi mật khẩu được kiểm tra theo thứ tự cố định là mật khẩu cũ phải khớp trước, sau đó mật khẩu mới phải đủ dài, nhờ đó người không biết mật khẩu cũ không dò được quy tắc đặt mật khẩu mới.

[FIG:diagrams/src/out/seq_07_doi_mat_khau.png|Hình 3.13 - Sơ đồ tuần tự: Cập nhật hồ sơ và đổi mật khẩu|13.5|13.5]

Sau khi đổi mật khẩu thành công, phiên hiện tại vẫn tiếp tục hoạt động vì phương thức đổi mật khẩu chỉ cập nhật giá trị băm mà không xóa token. Điều này khác với một số hệ thống thu hồi toàn bộ phiên khi đổi mật khẩu và được ghi vào danh sách hạn chế ở chương 4.

### 3.4.8. Quản trị viên cập nhật trạng thái đơn hàng

Ba hành vi của thao tác ở hình 3.14 cần được ghi rõ. Thứ nhất, giá trị trạng thái được chuyển thành chữ in hoa trước khi so khớp với kiểu liệt kê, nên chuỗi viết thường vẫn được chấp nhận còn giá trị ngoài kiểu liệt kê bị từ chối bằng lỗi yêu cầu không hợp lệ. Thứ hai, hệ thống không ràng buộc thứ tự chuyển trạng thái: mọi giá trị trong kiểu liệt kê đều được chấp nhận từ mọi trạng thái hiện tại, kể cả việc chuyển từ đã giao về chờ xử lý — đây là hạn chế cần nêu, không phải tính năng. Thứ ba, nếu trạng thái mới trùng trạng thái hiện tại, phương thức trả về đơn mà không ghi thêm dòng lịch sử.

[FIG:diagrams/src/out/seq_08_ql_don_hang.png|Hình 3.14 - Sơ đồ tuần tự: Quản trị viên cập nhật trạng thái đơn hàng|13.5|13.5]

Việc hoàn kho khi hủy chỉ xảy ra khi trạng thái cũ khác trạng thái hủy, nhờ đó không xảy ra hoàn kho hai lần cho cùng một đơn. Hệ thống không kiểm tra việc hoàn kho này có làm tồn kho vượt quá giá trị ban đầu hay không trong trường hợp quản trị viên đã tự điều chỉnh tồn kho bằng tay ở giữa quy trình.

### 3.4.9. Quản trị viên thêm, sửa, xóa sản phẩm

Hình 3.15 gộp bốn thao tác thành bốn khối nối tiếp, mỗi khối có nhánh lỗi riêng. Hai loại lỗi có nguồn gốc khác nhau: lỗi trùng mã hàng được phát hiện ở tầng cơ sở dữ liệu vì mã hàng có ràng buộc duy nhất và được ánh xạ thành mã 409; lỗi điều chỉnh tồn kho xuống dưới 0 được phát hiện ở lớp dịch vụ và trả về mã 400. Phân biệt hai loại này quan trọng khi viết kịch bản kiểm thử.

[FIG:diagrams/src/out/seq_09_ql_san_pham.png|Hình 3.15 - Sơ đồ tuần tự: Quản trị viên thêm, sửa, xoá sản phẩm|13.5|13.5]

Thao tác xóa có một ràng buộc ngầm: nếu sản phẩm đã xuất hiện trong bất kỳ dòng đơn hàng nào thì việc xóa sẽ vi phạm khóa ngoại và bị từ chối với mã 409. Với dữ liệu mô phỏng gồm hơn một nghìn đơn, phần lớn sản phẩm đã được tham chiếu, nên thao tác xóa chỉ thành công với sản phẩm mới tạo và chưa bán được lần nào.

### 3.4.10. Quản lý mã giảm giá và áp dụng khi thanh toán

Hình 3.16 gộp ba kịch bản: tạo mã ở khu quản trị, xem trước số tiền giảm ở trang thanh toán, và ghi nhận lượt dùng khi đơn được tạo. Mã giảm giá được chuẩn hóa bằng cách bỏ khoảng trắng hai đầu và chuyển thành chữ in hoa trước khi kiểm tra trùng, nên hai mã chỉ khác nhau về chữ hoa chữ thường không thể cùng tồn tại. Thao tác xem trước không bao giờ trả lỗi: mọi trường hợp không hợp lệ đều trả về 0, kể cả khi mã rỗng hoặc giá trị đơn bằng 0, nhờ đó giao diện thanh toán không phải xử lý nhiều loại lỗi khác nhau.

[FIG:diagrams/src/out/seq_10_ql_voucher.png|Hình 3.16 - Sơ đồ tuần tự: Quản lý mã giảm giá và áp dụng khi thanh toán|13.5|13.5]

Số tiền giảm được tính theo hai công thức tùy loại mã: với loại giảm theo phần trăm, số tiền giảm bằng giá trị đơn nhân với phần trăm rồi chia một trăm, sau đó lấy giá trị nhỏ hơn giữa kết quả và mức giảm tối đa nếu mức tối đa được khai báo; với loại giảm theo số tiền, số tiền giảm đúng bằng giá trị khai báo. Cả hai công thức đều bị chặn trên bởi giá trị đơn, nên tổng tiền sau giảm không bao giờ âm.

### 3.4.11. Trợ lý ảo trả lời câu hỏi

Cấu trúc của hình 3.17 phản ánh trực tiếp thứ tự ưu tiên bốn nhánh của tầng luật, và khung tùy chọn ở cuối phản ánh việc gọi mô hình ngôn ngữ là bước không bắt buộc. Bước chuẩn hóa câu hỏi là chi tiết quyết định chất lượng của toàn bộ tầng luật: câu hỏi được chuyển về chữ thường và bỏ toàn bộ dấu tiếng Việt bằng một bảng ánh xạ, nhờ đó câu hỏi có dấu và không dấu cho cùng kết quả, đổi lại cách này không xử lý được cách viết tắt tùy ý hay lỗi chính tả của người dùng.

[FIG:diagrams/src/out/seq_11_chatbox.png|Hình 3.17 - Sơ đồ tuần tự: Trợ lý ảo trả lời câu hỏi|13.5|13.5]

Nhánh tra cứu đơn hàng được đặt ưu tiên cao nhất vì có mẫu nhận dạng rõ ràng và câu trả lời mang tính cá nhân cao nhất. Điều kiện bảo vệ quyền riêng tư nằm trong nhánh này: kể cả khi mã đơn tồn tại, thông tin chỉ được trả về nếu đơn thuộc đúng khách đang đăng nhập; người hỏi chưa đăng nhập nhận được yêu cầu đăng nhập thay vì thông tin đơn.

### 3.4.12. Chạy phân tích và dự báo theo yêu cầu

Hình 3.18 là sơ đồ duy nhất có hai luồng thời gian song song: luồng yêu cầu của giao diện kết thúc sớm sau khi nhận mã công việc, còn luồng nền tiếp tục xử lý và được giao diện hỏi trạng thái theo chu kỳ. Lý do phải chạy ở luồng nền là thời gian xử lý vượt giới hạn hợp lý của một yêu cầu HTTP: một lần chạy phải đọc toàn bộ đơn hàng trong kỳ, chạy kiểm chứng lùi cho bốn phương pháp dự báo, rồi có thể phải chờ một lời gọi dịch vụ bên ngoài.

[FIG:diagrams/src/out/seq_12_phan_tich_ai.png|Hình 3.18 - Sơ đồ tuần tự: Chạy phân tích AI theo yêu cầu|13.5|13.5]

Cơ chế giới hạn tần suất năm phút được đặt ở lớp điều khiển, kiểm tra thời điểm của công việc gần nhất trước khi tạo công việc mới; cơ chế này bảo vệ cả máy chủ và hạn mức gọi dịch vụ bên ngoài, nhưng có hệ quả là người vận hành không thể chạy lại ngay sau khi phát hiện một kết quả bất thường.

### 3.4.13. Đánh giá sản phẩm đã mua

Hình 3.19 thể hiện hai nhánh kiểm tra khác nhau của thao tác đánh giá, tương ứng với việc yêu cầu có kèm mã đơn hàng hay không. Khi yêu cầu có kèm mã đơn, đơn đó phải thuộc về người đánh giá, phải chứa sản phẩm được đánh giá và phải ở trạng thái đã giao. Khi yêu cầu không kèm mã đơn, hệ thống chỉ kiểm tra người đánh giá đã từng mua sản phẩm trong một đơn không bị hủy hay chưa, không yêu cầu đơn đó đã giao.

[FIG:diagrams/src/out/seq_13_danh_gia.png|Hình 3.19 - Sơ đồ tuần tự: Đánh giá sản phẩm đã mua|13.5|13.5]

Hai nhánh cũng giới hạn khác nhau về số lần đánh giá: nhánh có mã đơn giới hạn một đánh giá cho mỗi đơn, nhánh không có mã đơn giới hạn một đánh giá cho mỗi sản phẩm. Đây là điểm không nhất quán trong thiết kế hiện tại; báo cáo ghi nhận trung thực thay vì mô tả một quy tắc chung không tồn tại, và đưa việc thống nhất hai nhánh vào danh sách hạn chế ở chương 4.

### 3.4.14. Xuất dữ liệu báo cáo ra CSV

Ba điểm cuối ở hình 3.20 đều trả về nội dung văn bản có kiểu nội dung là CSV kèm tiêu đề gợi ý tên tệp và đều yêu cầu quyền quản trị. Ba ký tự đầu của tệp là ký tự đánh dấu thứ tự byte, được thêm vào để phần mềm bảng tính nhận đúng bảng mã khi mở tệp; nếu thiếu, tiếng Việt sẽ hiển thị sai trên một số phiên bản phần mềm. Các giá trị chứa dấu phẩy hoặc dấu ngoặc kép được bọc trong ngoặc kép và các dấu ngoặc kép bên trong được nhân đôi, theo đúng quy ước của định dạng CSV.

[FIG:diagrams/src/out/seq_14_xuat_csv.png|Hình 3.20 - Sơ đồ tuần tự: Xuất dữ liệu báo cáo ra CSV|13.5|13.5]

### 3.4.15. Xem bảng điều khiển thống kê

Hình 3.21 gộp năm yêu cầu mà trang tổng quan gửi đi khi được mở, vì chúng độc lập với nhau và đều là thao tác đọc. Ba điểm cần lưu ý về cách tính số liệu: tổng doanh thu loại trừ các đơn đã hủy nhưng tổng số đơn thì không, nên hai con số này không nhất quán về phạm vi; doanh thu bảy ngày được khởi tạo đủ bảy điểm bằng 0 trước khi cộng dồn nên biểu đồ luôn liền mạch; danh sách sản phẩm bán chạy được tính bằng một truy vấn gộp nhóm trên bảng dòng hàng có loại trừ các dòng thuộc đơn đã hủy, thay vì nạp toàn bộ đơn vào bộ nhớ rồi đếm.

[FIG:diagrams/src/out/seq_15_dashboard.png|Hình 3.21 - Sơ đồ tuần tự: Xem bảng điều khiển thống kê|13.5|13.5]

## 3.5. Thiết kế dữ liệu

Các kịch bản tuần tự ở mục 3.4 vừa trình bày đã chỉ ra những trường dữ liệu nào được đọc và ghi trong từng chức năng. Mục này tổng hợp lại thành lược đồ dữ liệu: trước hết là sơ đồ thực thể liên kết ở mức vật lý, sau đó là từ điển dữ liệu của từng bảng, và cuối cùng là các quyết định thiết kế cần giải thích.

Toàn bộ nội dung của mục này được xây dựng từ việc truy vấn trực tiếp từ điển dữ liệu của cơ sở dữ liệu đang chạy, không dựa vào chú thích trong mã nguồn. Cách làm này bảo đảm sơ đồ phản ánh đúng cấu trúc đã được tạo ra trên đĩa, kể cả những chỗ khác với khai báo trong mã.

### 3.5.1. Sơ đồ thực thể liên kết

Cơ sở dữ liệu của hệ thống gồm mười một bảng, chia thành hai nhóm: nhóm nghiệp vụ gồm chín bảng và nhóm phục vụ phân tích gồm hai bảng. Sơ đồ ở hình 3.22 trình bày cả mười một bảng cùng khóa chính, các cột chính và quan hệ khóa ngoại.

[FIG:diagrams/src/out/erd_01_data_model.png|Hình 3.22 - Sơ đồ thực thể liên kết của cơ sở dữ liệu|14.0|10.0]

Trung tâm của sơ đồ là bảng đơn hàng, nơi hội tụ bốn quan hệ: một đơn thuộc về một khách hàng, một đơn có nhiều dòng hàng, mỗi dòng hàng trỏ tới một sản phẩm, và một đơn có nhiều mốc lịch sử trạng thái. Hai bảng đánh giá và mã giảm giá nằm ở rìa vì chúng tham chiếu tới các bảng trung tâm nhưng không có bảng nào tham chiếu ngược lại chúng. Hai bảng phục vụ phân tích đứng riêng vì chúng không có quan hệ khóa ngoại với nhóm nghiệp vụ.

Một quan hệ cần được giải thích vì nó không hiển thị như một khóa ngoại trên sơ đồ: quan hệ giữa bảng người dùng và bảng khách hàng. Bảng người dùng có cột tham chiếu tới mã khách hàng, nhưng ở mức cơ sở dữ liệu cột này không phải khóa ngoại có ràng buộc; quan hệ chỉ được duy trì bởi mã nguồn. Báo cáo ghi nhận đây là một điểm thiếu chặt chẽ của thiết kế hiện tại, vì cơ sở dữ liệu không ngăn được việc tạo một người dùng trỏ tới một khách hàng không tồn tại.

### 3.5.2. Từ điển dữ liệu các bảng nghiệp vụ

Bảng 3.8 trình bày từ điển dữ liệu của bảng sản phẩm, bảng được đọc nhiều nhất trong hệ thống.

[TABLE Bảng 3.8 - Từ điển dữ liệu bảng products | 4.0,3.0,4.0,4.5]
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| --- | --- | --- | --- |
| id | BIGINT | Khóa chính, tự tăng | Mã sản phẩm |
| name | VARCHAR(150) | Bắt buộc | Tên sản phẩm |
| sku | VARCHAR(30) | Bắt buộc, duy nhất | Mã hàng nội bộ, dạng DF-001 |
| category | VARCHAR(100) | Cho phép rỗng | Danh mục phân loại |
| unit | VARCHAR(20) | Mặc định "goi" | Đơn vị bán |
| price | DOUBLE | Cho phép rỗng | Đơn giá |
| stock | INT | Mặc định 0 | Số lượng tồn kho |
| description | VARCHAR(500) | Cho phép rỗng | Mô tả sản phẩm |
| image_url | VARCHAR(255) | Cho phép rỗng | Đường dẫn ảnh minh họa |
[END]

Bảng sản phẩm không có cột thời điểm tạo, đây là điểm cần nêu vì nó ảnh hưởng tới khả năng phân tích: hệ thống không thể trả lời câu hỏi sản phẩm nào được thêm trong tháng vừa qua, và không thể sắp xếp sản phẩm theo độ mới. `[CẦN XÁC NHẬN: bảng sản phẩm chưa có cột thời điểm tạo; thứ tự hiển thị mặc định dùng mã định danh giảm dần]`

Bảng 3.9 trình bày từ điển dữ liệu của bảng đơn hàng, bảng trung tâm của mô hình.

[TABLE Bảng 3.9 - Từ điển dữ liệu bảng orders | 4.2,4.0,3.6,3.7]
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| --- | --- | --- | --- |
| id | BIGINT | Khóa chính, tự tăng | Mã đơn hàng nội bộ |
| order_code | VARCHAR(40) | Bắt buộc, duy nhất | Mã đơn hiển thị cho người dùng |
| customer_id | BIGINT | Bắt buộc, khóa ngoại | Khách đặt hàng |
| total_amount | DOUBLE | Bắt buộc, mặc định 0 | Tổng tiền sau khi trừ giảm giá |
| discount_amount | DOUBLE | Bắt buộc, mặc định 0 | Số tiền được giảm |
| voucher_code | VARCHAR(40) | Cho phép rỗng | Mã giảm giá đã áp dụng |
| status | ENUM | Bắt buộc, mặc định PENDING | Một trong năm trạng thái đơn |
| payment_method | ENUM | Bắt buộc, mặc định COD | COD hoặc TRANSFER |
| note | VARCHAR(255) | Cho phép rỗng | Ghi chú của khách |
| created_at | DATETIME(6) | Bắt buộc | Thời điểm tạo đơn |
[END]

Cột mã đơn hàng được sinh tự động theo công thức gồm tiền tố hai chữ cái, mười bảy chữ số thời gian tới mili giây và ba chữ số ngẫu nhiên. Cách sinh này cho mã đơn dễ đọc và gần như không trùng, nhưng không bảo đảm duy nhất về mặt toán học; ràng buộc duy nhất ở mức cơ sở dữ liệu là lớp bảo vệ cuối cùng. Mã đơn cũng là thứ được dùng để khách hàng tra cứu đơn qua trợ lý ảo, nên việc mã chứa thời điểm tạo có ý nghĩa thực tiễn.

Hai cột cần được giải thích vì chúng liên quan tới tính đúng đắn của số liệu. Cột tổng tiền lưu giá trị sau khi trừ giảm giá, còn cột số tiền giảm giá lưu giá trị giảm riêng, nên tổng tiền trước giảm có thể tính lại bằng cách cộng hai cột. Cột mã giảm giá lưu chuỗi mã chứ không lưu tham chiếu tới bảng mã giảm giá, điều này cho phép giữ nguyên mã trên đơn kể cả khi mã giảm giá bị xóa khỏi hệ thống.

Bảng 3.10 trình bày từ điển dữ liệu của bảng dòng hàng, nơi chứa quyết định thiết kế quan trọng nhất về mặt bảo toàn dữ liệu lịch sử.

[TABLE Bảng 3.10 - Từ điển dữ liệu bảng order_items | 4.0,3.2,3.8,4.5]
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| --- | --- | --- | --- |
| id | BIGINT | Khóa chính, tự tăng | Mã dòng hàng |
| order_id | BIGINT | Bắt buộc, khóa ngoại | Đơn hàng chứa dòng này |
| product_id | BIGINT | Bắt buộc, khóa ngoại | Sản phẩm được mua |
| product_name | VARCHAR(150) | Bắt buộc | Tên sản phẩm sao chép tại thời điểm đặt |
| quantity | INT | Bắt buộc, từ 1 trở lên | Số lượng mua |
| price | DOUBLE | Bắt buộc, không âm | Đơn giá sao chép tại thời điểm đặt |
[END]

Việc sao chép tên và đơn giá vào dòng hàng là quyết định thiết kế có chủ đích. Nếu chỉ lưu tham chiếu tới sản phẩm, một đơn hàng cũ sẽ hiển thị giá hiện tại thay vì giá khách đã trả, và toàn bộ báo cáo doanh thu lịch sử sẽ sai mỗi khi quản trị viên đổi giá. Cách lưu sao chép này đánh đổi một chút dư thừa dữ liệu để lấy tính đúng đắn của số liệu lịch sử.

Bảng 3.11 trình bày từ điển dữ liệu của bảng lịch sử trạng thái, bảng chỉ được ghi thêm và không bao giờ bị sửa hay xóa trong quá trình vận hành bình thường.

[TABLE Bảng 3.11 - Từ điển dữ liệu bảng order_status_history | 4.0,3.2,3.8,4.5]
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| --- | --- | --- | --- |
| id | BIGINT | Khóa chính, tự tăng | Mã bản ghi |
| order_id | BIGINT | Bắt buộc, khóa ngoại | Đơn hàng được ghi nhận |
| status | ENUM | Bắt buộc | Trạng thái tại thời điểm ghi |
| note | VARCHAR(500) | Cho phép rỗng | Ghi chú của lần chuyển trạng thái |
| created_at | DATETIME(6) | Bắt buộc | Thời điểm ghi nhận |
[END]

Bảng này có số dòng lớn nhất trong toàn bộ cơ sở dữ liệu vì mỗi đơn hàng mô phỏng đều có ít nhất một dòng và nhiều đơn có thêm các dòng chuyển trạng thái. Với dữ liệu hiện tại, số dòng của bảng này gấp khoảng ba lần số đơn hàng, phản ánh việc phần lớn đơn đã đi qua vài trạng thái trước khi tới trạng thái cuối.

Bảng 3.12 trình bày từ điển dữ liệu của bảng mã giảm giá.

[TABLE Bảng 3.12 - Từ điển dữ liệu bảng vouchers | 4.0,3.2,3.8,4.5]
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
| --- | --- | --- | --- |
| id | BIGINT | Khóa chính, tự tăng | Mã bản ghi |
| code | VARCHAR(40) | Bắt buộc, duy nhất | Mã giảm giá, lưu dạng chữ in hoa |
| type | ENUM | Bắt buộc, mặc định AMOUNT | PERCENT hoặc AMOUNT |
| discount_value | DOUBLE | Bắt buộc, dương | Giá trị giảm theo loại |
| max_discount | DOUBLE | Cho phép rỗng | Mức giảm tối đa, chỉ dùng cho loại phần trăm |
| min_order | DOUBLE | Cho phép rỗng | Giá trị đơn tối thiểu để áp dụng |
| start_date | DATE | Bắt buộc | Ngày bắt đầu hiệu lực |
| end_date | DATE | Bắt buộc | Ngày hết hiệu lực |
| quantity | INT | Cho phép rỗng | Tổng số lượt phát hành, rỗng nghĩa là không giới hạn |
| used_count | INT | Bắt buộc, mặc định 0 | Số lượt đã dùng |
| active | BIT(1) | Bắt buộc, mặc định bật | Cờ bật tắt |
| description | VARCHAR(255) | Cho phép rỗng | Mô tả |
| created_at | DATETIME(6) | Cho phép rỗng | Thời điểm tạo |
[END]

Tên cột `discount_value` thay vì `value` là một chi tiết có lý do lịch sử: `value` là từ khóa dành riêng trong H2 phiên bản 2, và chú thích trong mã nguồn ghi rõ lý do đổi tên. Chi tiết này cho thấy dự án từng chạy thử trên H2 trước khi chuyển sang MySQL, và cũng là một ví dụ về việc cấu trúc dữ liệu bị ảnh hưởng bởi lựa chọn công nghệ ở giai đoạn trước.

Bảng 3.13 trình bày từ điển dữ liệu của hai bảng còn lại trong nhóm nghiệp vụ, gồm bảng người dùng, bảng khách hàng, bảng token và bảng đánh giá, được gộp vào một bảng để tránh chia nhỏ quá mức.

[TABLE Bảng 3.13 - Từ điển dữ liệu nhóm bảng tài khoản và đánh giá | 3.4,2.6,3.6,5.2]
| Bảng | Cột chính | Kiểu và ràng buộc | Mô tả |
| --- | --- | --- | --- |
| users | id, name, email, password_hash, phone, address, role, customer_id, created_at | email duy nhất và bắt buộc; password_hash dài 255; role là ENUM hai giá trị | Tài khoản đăng nhập; mật khẩu lưu dạng băm có muối |
| customers | id, name, email, phone, address | email duy nhất và bắt buộc | Hồ sơ khách hàng dùng cho đơn hàng, tách khỏi tài khoản |
| auth_tokens | id, token, user_id, expires_at | token dài 64 và duy nhất; user_id bắt buộc, khóa ngoại | Phiên đăng nhập; xóa dòng là thu hồi phiên |
| reviews | id, product_id, user_id, order_id, rating, comment, created_at | rating từ 1 tới 5; order_id cho phép rỗng | Đánh giá sản phẩm, có thể gắn với một đơn cụ thể |
[END]

Bảng 3.14 trình bày từ điển dữ liệu của hai bảng phục vụ phân tích.

[TABLE Bảng 3.14 - Từ điển dữ liệu nhóm bảng phân tích | 3.6,4.0,3.4,4.5]
| Bảng | Cột chính | Kiểu và ràng buộc | Mô tả |
| --- | --- | --- | --- |
| analytics_jobs | id, status, error, created_at, updated_at | status dài 20, nhận bốn giá trị chờ, đang chạy, xong, lỗi | Theo dõi một lần chạy phân tích ở luồng nền |
| analytics_snapshots | id, payload_json, period_days, status, source, error, created_at | payload_json kiểu TEXT; source nhận giá trị ai hoặc fallback | Ảnh chụp toàn bộ kết quả phân tích của một lần chạy |
[END]

Việc lưu toàn bộ kết quả phân tích vào một cột văn bản lớn thay vì tách thành nhiều bảng có hai hệ quả. Ưu điểm là việc đọc kết quả mới nhất chỉ cần một truy vấn và cấu trúc kết quả có thể thay đổi mà không phải di trú lược đồ. Hạn chế là cơ sở dữ liệu không kiểm soát được tính đúng đắn của nội dung bên trong, và không thể truy vấn trực tiếp vào từng phần của kết quả bằng câu lệnh quan hệ. Với mục đích hiển thị một ảnh chụp để người vận hành đọc, cách lưu này là phù hợp; với mục đích phân tích lịch sử nhiều kỳ thì cần thiết kế lại.

### 3.5.3. Các quyết định thiết kế dữ liệu

Ba quyết định thiết kế dữ liệu dưới đây cần được giải thích vì chúng không hiển nhiên khi chỉ nhìn vào sơ đồ.

**Tách hồ sơ khách hàng khỏi tài khoản đăng nhập.** Hệ thống dùng hai bảng riêng: bảng khách hàng giữ thông tin dùng cho đơn hàng, bảng người dùng giữ thông tin dùng cho đăng nhập. Cách tách này cho phép tồn tại những hồ sơ khách hàng chưa có tài khoản, điều cần thiết để nạp dữ liệu đơn hàng lịch sử từ trước khi hệ thống có chức năng đăng ký. Đổi lại, dữ liệu họ tên và điện thoại bị trùng ở hai nơi, và mã nguồn phải tự đồng bộ hai bản ghi mỗi khi người dùng cập nhật hồ sơ.

**Không có bảng giỏ hàng.** Giỏ hàng được lưu hoàn toàn ở trình duyệt. Quyết định này loại bỏ nhu cầu đồng bộ giỏ giữa các thiết bị và tránh phải dọn dẹp các giỏ hàng bỏ dở, nhưng cũng loại bỏ khả năng phân tích hành vi bỏ giỏ và không cho phép khách hàng tiếp tục giỏ hàng trên thiết bị khác.

**Không có bảng liên hệ.** Hệ thống không có thực thể lưu yêu cầu liên hệ của khách hàng. Thông tin liên hệ của cửa hàng chỉ tồn tại dưới dạng nội dung tĩnh trên giao diện và trong câu trả lời của trợ lý ảo. `[CẦN XÁC NHẬN: chưa có chức năng tiếp nhận và quản lý liên hệ từ khách hàng]`

## 3.6. Thiết kế lớp

### 3.6.1. Sơ đồ lớp các thực thể nghiệp vụ

Sơ đồ ở hình 3.23 trình bày chín lớp thực thể nghiệp vụ cùng các thuộc tính chính và quan hệ giữa chúng. Các thuộc tính phụ trợ như điểm đánh giá trung bình không được đưa vào vì chúng không được lưu trong cơ sở dữ liệu mà chỉ được tính tại thời điểm truy vấn.

[FIG:diagrams/src/out/cd_01_tong_quat.png|Hình 3.23 - Sơ đồ lớp các thực thể nghiệp vụ|12.5|11.0]

Quan hệ quan trọng nhất trên sơ đồ là quan hệ hợp thành giữa lớp đơn hàng và lớp dòng hàng, thể hiện bằng hình thoi đặc ở phía đơn hàng. Quan hệ này mang ý nghĩa hợp thành chứ không phải liên kết thông thường vì dòng hàng không có vòng đời độc lập: khi đơn hàng bị xóa thì các dòng hàng của nó cũng bị xóa theo, và điều này được khai báo tường minh trong mã nguồn bằng thuộc tính xóa dây chuyền kèm thuộc tính xóa mồ côi.

Hai lớp phục vụ phân tích không được đưa vào sơ đồ này. Chúng đã xuất hiện trong sơ đồ thực thể liên kết ở hình 3.22, và việc đưa chúng vào sơ đồ lớp sẽ làm hình vượt quá giới hạn đọc được khi in trên khổ giấy A4. Đây là đánh đổi có chủ đích giữa tính đầy đủ và tính khả đọc, và được ghi rõ để người đọc không hiểu nhầm rằng hệ thống chỉ có chín lớp thực thể.

### 3.6.2. Sơ đồ lớp phân tầng theo kiến trúc MVC

Sơ đồ ở hình 3.24 trình bày cách mã nguồn được phân tầng: lớp điều khiển tiếp nhận yêu cầu, lớp dịch vụ chứa quy tắc nghiệp vụ, lớp truy cập dữ liệu giao tiếp với cơ sở dữ liệu, và lớp thực thể mang dữ liệu giữa các tầng.

[FIG:diagrams/src/out/cd_02_phan_lop.png|Hình 3.24 - Sơ đồ lớp phân lớp theo kiến trúc MVC|10.5|14.5]

Sơ đồ này thể hiện một đặc điểm kiến trúc quan trọng của hệ thống: chiều phụ thuộc chỉ đi một hướng, từ lớp điều khiển xuống lớp dịch vụ rồi xuống lớp truy cập dữ liệu. Lớp thực thể không phụ thuộc vào lớp nào trong ba lớp kia. Nhờ vậy có thể thay đổi cách lưu trữ mà không ảnh hưởng tới lớp điều khiển, và có thể kiểm thử lớp dịch vụ độc lập với giao diện.

Một ngoại lệ có chủ đích so với kiến trúc thuần túy cần được nêu: một lớp điều khiển trong hệ thống đọc trực tiếp lớp truy cập dữ liệu thay vì đi qua lớp dịch vụ, cụ thể là lớp điều khiển xuất dữ liệu. Lý do là thao tác xuất chỉ đọc và định dạng lại dữ liệu, không chứa quy tắc nghiệp vụ nào, nên việc thêm một lớp dịch vụ trung gian chỉ làm tăng số tệp mà không thêm giá trị. Báo cáo ghi nhận đây là một vi phạm có ý thức đối với quy ước phân tầng, và đưa việc tách lớp dịch vụ cho phần xuất dữ liệu vào danh sách cải tiến ở chương 4.

### 3.6.3. Đối chiếu sơ đồ lớp với mã nguồn

Bảng 3.15 liệt kê các lớp chính của hệ thống theo từng tầng, kèm số dòng của mỗi lớp tại thời điểm thực hiện khóa luận. Bảng này vừa là bản đối chiếu giúp kiểm tra sơ đồ lớp ở hình 3.24 có khớp với mã nguồn hay không, vừa là cơ sở cho phần đánh giá cấu trúc mã nguồn ở chương 4.

[TABLE Bảng 3.15 - Các lớp chính của hệ thống theo tầng kiến trúc | 3.2,3.6,2.2,6.5]
| Tầng | Lớp tiêu biểu | Số dòng | Trách nhiệm chính |
| --- | --- | --- | --- |
| Điều khiển | AnalyticsController | 218 | Mười điểm cuối phân tích, kiểm tra tần suất chạy |
| Điều khiển | OrderController | 83 | Sáu điểm cuối đơn hàng, ép mã khách hàng theo phiên |
| Điều khiển | ProductController | 78 | Tám điểm cuối sản phẩm, nạp điểm đánh giá |
| Dịch vụ | AnalyticsAiService | 704 | Điều phối pipeline phân tích, kiểm tra chéo, sinh kết quả dự phòng |
| Dịch vụ | AnalyticsService | 340 | Tính RFM, nguy cơ rời bỏ, dự báo, gợi ý sản phẩm |
| Dịch vụ | AssistantService | 297 | Bốn nhánh xử lý câu hỏi của trợ lý ảo |
| Dịch vụ | OrderService | 238 | Tạo đơn, cập nhật trạng thái, hoàn kho, ghi lịch sử |
| Dịch vụ | AuthService | 204 | Đăng ký, đăng nhập, băm mật khẩu, quản lý token |
| Cấu hình | DataSeeder | 476 | Sinh dữ liệu mô phỏng khi cơ sở dữ liệu rỗng |
| Thực thể | Voucher | 210 | Mã giảm giá và các quy tắc tính giảm |
| Truy cập dữ liệu | OrderRepository | 91 | Truy vấn đơn hàng, phân trang hai bước, thống kê doanh thu |
[END]

Số dòng trong bảng là tổng số dòng của tệp chứa lớp đó, bao gồm cả dòng trống, dòng chú thích, phần khai báo gói và khai báo phụ thuộc. Nhóm dùng cách đếm này vì nó tái lập được bằng một lệnh duy nhất và không phụ thuộc vào công cụ phân tích mã nguồn.

## 3.7. Tổng kết chương

Chương này đã trình bày toàn bộ kết quả phân tích và thiết kế của hệ thống DryFood.

Phần khảo sát yêu cầu đã xác lập ba mươi tám yêu cầu chức năng và mười sáu yêu cầu phi chức năng, mỗi yêu cầu đều được gắn với điểm cuối API hoặc cơ chế kỹ thuật cụ thể đang tồn tại trong mã nguồn.

Phần tác nhân và use case đã xác định ba tác nhân từ đúng hai giá trị vai trò trong mã nguồn cộng với trạng thái chưa đăng nhập, và trình bày sáu sơ đồ use case: một sơ đồ tổng quát và năm sơ đồ phân hệ. Các quan hệ `«include»` và `«extend»` được gán dựa trên việc đối chiếu với luồng điều khiển thật, không dựa trên cảm tính về mức độ quan trọng của chức năng.

Phần thiết kế tương tác đã trình bày mười lăm kịch bản tuần tự, bao trùm toàn bộ các luồng chức năng chính. Quá trình vẽ các sơ đồ này đã phát hiện và sửa một số điểm mô tả sai trong bản nháp ban đầu, trong đó đáng chú ý là việc hủy đơn hàng có hoàn lại tồn kho và việc truy cập trái phép trả về mã 404 chứ không phải 403.

Phần thiết kế dữ liệu đã trình bày sơ đồ thực thể liên kết của mười một bảng, từ điển dữ liệu của từng nhóm bảng, và ba quyết định thiết kế cần giải thích: tách hồ sơ khách hàng khỏi tài khoản, không có bảng giỏ hàng, và không có bảng liên hệ.

Phần thiết kế lớp đã trình bày hai sơ đồ lớp với hai mục đích khác nhau, cùng bảng đối chiếu giữa các lớp chính và số dòng mã nguồn.

Trên cơ sở thiết kế đã trình bày, chương 4 sẽ trình bày kết quả triển khai thực tế: môi trường chạy, cấu trúc mã nguồn, giao diện đã hoạt động, kết quả kiểm thử ở ba mức và phần đánh giá thẳng thắn về những gì hệ thống đã làm được và chưa làm được.
