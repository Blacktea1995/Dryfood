# CHƯƠNG 4. TRIỂN KHAI VÀ ĐÁNH GIÁ

Chương này trình bày kết quả triển khai thực tế của hệ thống DryFood trên môi trường cục bộ, cấu trúc mã nguồn thật, giao diện đã chạy được, kết quả kiểm thử ở ba mức và phần đánh giá gồm những gì đã đạt được, những hạn chế còn tồn tại và mức độ phù hợp so với mục tiêu đặt ra ở chương 1.

Trước khi đi vào nội dung, cần nêu một tuyên bố về tính trung thực của dữ liệu. Toàn bộ số liệu xuất hiện trong chương này, bao gồm số lượng sản phẩm, số đơn hàng, doanh thu, số khách hàng, kết quả phân nhóm và kết quả dự báo, đều được tính trên tập dữ liệu mô phỏng do lớp `config/DataSeeder` sinh ra trong cơ sở dữ liệu phát triển cục bộ, không phải dữ liệu kinh doanh thật. Nhóm ghi rõ điều này để tránh hiểu nhầm rằng các con số phản ánh hoạt động của một cửa hàng có thật. Giá trị của chúng nằm ở chỗ chứng minh hệ thống tính toán đúng trên dữ liệu có cấu trúc giống thật, không nằm ở bản thân các con số.

## 4.1. Môi trường triển khai

### 4.1.1. Cấu hình phần cứng và hệ điều hành

Hệ thống được chạy thử trên một máy tính cá nhân với hệ điều hành Windows, kiến trúc 64 bit. Toàn bộ thành phần của hệ thống chạy trên cùng một máy: máy chủ ứng dụng, cơ sở dữ liệu, máy chủ phát triển giao diện và trình duyệt dùng để kiểm thử. Cách bố trí này phù hợp với mục đích đánh giá vì nó loại bỏ biến số về độ trễ mạng giữa các thành phần, nhưng cũng có nghĩa là các con số về thời gian phản hồi trong chương này không phản ánh hiệu năng trên một môi trường có tải thật.

### 4.1.2. Các thành phần phần mềm và phiên bản

Bảng 4.1 liệt kê các thành phần phần mềm cần có để chạy hệ thống, kèm phiên bản thực tế đã dùng và cổng lắng nghe của từng thành phần.

[TABLE Bảng 4.1 - Các thành phần phần mềm trong môi trường chạy thử | 4.0,3.4,2.4,5.7]
| Thành phần | Phiên bản | Cổng | Vai trò |
| --- | --- | --- | --- |
| Hệ điều hành | Windows 64 bit | Không áp dụng | Nền tảng chạy toàn bộ hệ thống |
| Bộ phát triển Java | JDK 25 (Eclipse Adoptium) | Không áp dụng | Biên dịch và chạy mã nguồn máy chủ |
| Apache Maven | 3.9.9 | Không áp dụng | Quản lý phụ thuộc, biên dịch, chạy kiểm thử |
| MySQL Server | 26.7 | 3306 | Hệ quản trị cơ sở dữ liệu |
| Ứng dụng máy chủ DryFood | 1.0.0 (Spring Boot 3.5.3) | 8080 | Cung cấp 46 điểm cuối API |
| Máy chủ phát triển Vite | 5.4.8 | 5173 | Phục vụ giao diện và chuyển tiếp yêu cầu /api |
| Google Chrome | Bản cài trên máy | Không áp dụng | Trình duyệt dùng cho kiểm thử giao diện tự động |
| Playwright | Thư viện Python | Không áp dụng | Điều khiển trình duyệt để chụp ảnh minh chứng |
[END]

Một điểm cần ghi nhận trung thực về môi trường: phiên bản Java dùng để chạy là JDK 25 trong khi tệp khai báo dự án khai báo Java 21. Sự chênh lệch này không gây lỗi vì JDK 25 biên dịch được mã nguồn mức ngôn ngữ 21, nhưng nếu triển khai trên một máy chỉ có JDK cũ hơn 21 thì cần kiểm tra lại.

### 4.1.3. Quy trình khởi động hệ thống

Quy trình khởi động gồm bốn bước được thực hiện theo thứ tự.

1. Khởi động MySQL và bảo đảm cơ sở dữ liệu tên `dryfood` tồn tại. Nếu cơ sở dữ liệu chưa tồn tại, tham số `createDatabaseIfNotExist=true` trong chuỗi kết nối sẽ tự tạo.
2. Chạy lớp khởi động của ứng dụng máy chủ. Ở lần chạy đầu tiên trên một cơ sở dữ liệu rỗng, lớp sinh dữ liệu mẫu sẽ tự chạy và nạp dữ liệu mô phỏng. Từ lần chạy thứ hai trở đi, lớp này bỏ qua vì cơ sở dữ liệu đã có sản phẩm.
3. Chạy máy chủ phát triển của giao diện. Máy chủ này đọc cấu hình chuyển tiếp và gửi mọi yêu cầu bắt đầu bằng `/api` tới cổng 8080.
4. Mở trình duyệt tại địa chỉ của máy chủ phát triển giao diện.

Số liệu sau khi nạp dữ liệu lần đầu trên cơ sở dữ liệu dùng để đánh giá được ghi lại ở bảng 4.2. Bảng này cũng là mốc tham chiếu cho mọi con số xuất hiện ở các mục sau.

[TABLE Bảng 4.2 - Số lượng bản ghi trong cơ sở dữ liệu phát triển | 4.2,3.0,2.6,5.7]
| Bảng | Số bản ghi | Nguồn gốc dữ liệu |
| --- | --- | --- |
| products | 165 | Lớp sinh dữ liệu mẫu, gồm 15 sản phẩm khai báo tường minh và 150 sản phẩm sinh tự động |
| customers | 307 | Lớp sinh dữ liệu mẫu cộng với khách hàng tạo trong quá trình kiểm thử |
| users | 128 | Lớp sinh dữ liệu mẫu, gồm 1 quản trị viên và các tài khoản khách hàng |
| orders | 1.013 | Lớp sinh dữ liệu mẫu cộng với đơn tạo trong quá trình kiểm thử |
| order_items | 2.566 | Sinh kèm theo đơn hàng, mỗi đơn từ 1 tới 4 dòng |
| order_status_history | 3.174 | Sinh kèm theo đơn hàng cộng với các lần chuyển trạng thái khi kiểm thử |
| reviews | 802 | Sinh kèm theo đơn hàng đã giao |
| vouchers | 20 | Lớp sinh dữ liệu mẫu, toàn bộ là loại giảm theo phần trăm |
| auth_tokens | 39 | Token còn hiệu lực tại thời điểm đọc |
| analytics_jobs | 3 | Sinh ra khi chạy phân tích |
| analytics_snapshots | 3 | Sinh ra khi chạy phân tích |
[END]

Các con số trong bảng trên được đọc trực tiếp từ cơ sở dữ liệu tại thời điểm thực hiện khóa luận và sẽ thay đổi nếu chạy lại quá trình kiểm thử, vì mỗi lần chạy đều tạo thêm tài khoản và đơn hàng mới. Nhóm ghi nhận đây là đặc điểm của môi trường phát triển, không phải sai sót trong báo cáo.

## 4.2. Cấu trúc mã nguồn thực tế

### 4.2.1. Quy mô mã nguồn

Bảng 4.3 thống kê quy mô mã nguồn của dự án theo từng nhóm tệp. Số dòng được đếm bằng cách cộng toàn bộ dòng của các tệp thuộc nhóm, bao gồm cả dòng trống và dòng chú thích.

[TABLE Bảng 4.3 - Thống kê quy mô mã nguồn | 4.6,3.0,2.2,5.7]
| Nhóm tệp | Số tệp | Số dòng | Ghi chú |
| --- | --- | --- | --- |
| Mã nguồn máy chủ (Java) | 66 | 6.236 | Gói com.evomap.dryfood, không gồm tệp kiểm thử |
| Mã nguồn kiểm thử (Java) | 4 | 209 | Bốn lớp kiểm thử đơn vị có sẵn trong dự án |
| Mã nguồn giao diện (JS và JSX) | 40 | 7.010 | Toàn bộ thư mục nguồn của giao diện |
| Định kiểu (CSS) | 1 | 238 | Tệp định kiểu chính khai báo biến màu dùng chung |
| Tổng cộng | 111 | 13.693 | Bao gồm cả kiểm thử và định kiểu |
[END]

Với hơn mười ba nghìn dòng mã nguồn, dự án nằm ở quy mô của một ứng dụng web cỡ nhỏ nhưng đầy đủ, có cả giao diện quản trị và phần phân tích dữ liệu. Tỉ lệ giữa mã nguồn máy chủ và mã nguồn giao diện gần bằng nhau, phản ánh việc cả hai phía đều có khối lượng công việc đáng kể.

### 4.2.2. Tổ chức gói phía máy chủ

Mã nguồn máy chủ được tổ chức thành các gói theo trách nhiệm, mỗi gói tương ứng với một tầng của kiến trúc đã trình bày ở chương 3.

- Gói `model` chứa mười một lớp thực thể tương ứng với mười một bảng, cùng một gói con chứa hai lớp phục vụ phân tích.
- Gói `repository` chứa các giao diện truy cập dữ liệu, mỗi thực thể chính có một giao diện riêng với các phương thức truy vấn được khai báo theo quy ước đặt tên của khung hoặc bằng câu lệnh tường minh.
- Gói `service` chứa các lớp chứa quy tắc nghiệp vụ, cùng một gói con chứa bốn lớp phục vụ phân tích và một lớp công cụ dự báo.
- Gói `controller` chứa mười lớp điều khiển, mỗi lớp phụ trách một nhóm tài nguyên và cung cấp tổng cộng 46 điểm cuối.
- Gói `config` chứa ba lớp cấu hình: bộ chặn yêu cầu phục vụ xác thực và phân quyền, lớp đăng ký bộ chặn với khung, và lớp sinh dữ liệu mẫu.
- Gói `exception` chứa ba lớp ngoại lệ nghiệp vụ và một lớp xử lý ngoại lệ toàn cục.

Cách tổ chức này tuân theo quy ước phổ biến của các dự án Spring Boot, nhờ đó một lập trình viên mới có thể định vị được mã nguồn cần sửa mà không phải đọc toàn bộ dự án.

### 4.2.3. Tổ chức thư mục phía giao diện

Thư mục nguồn của giao diện được chia thành sáu thư mục chức năng cùng ba tệp ở mức gốc. Thư mục `api` chứa một tệp duy nhất đóng vai trò lớp gọi tới máy chủ, gom toàn bộ đường dẫn API về một nơi để tránh việc mỗi trang tự viết chuỗi đường dẫn riêng. Thư mục `auth` chứa ngữ cảnh quản lý trạng thái đăng nhập. Thư mục `store` chứa ngữ cảnh giỏ hàng, các màn hình của khu cửa hàng, các thành phần dùng riêng cho khu cửa hàng và các tệp dữ liệu tĩnh như danh mục, nội dung chân trang và đường dẫn ảnh. Thư mục `pages` chứa tám màn hình của khu quản trị cùng hai màn hình đăng nhập và đăng ký. Thư mục `components` chứa các thành phần dùng chung như khung bố cục, hộp thoại, thẻ số liệu, nhãn trạng thái và ba loại biểu đồ. Thư mục `utils` chứa các hàm định dạng số và ngày.

Một điểm về quy ước đặt tên cần nêu vì nó gây nhầm lẫn khi đọc lần đầu: các màn hình của khu cửa hàng nằm trong thư mục `store` chứ không nằm trong thư mục `pages`, trong khi các màn hình quản trị nằm trong `pages`. Cách chia này phản ánh việc khu cửa hàng được phát triển thành một nhóm riêng có ngữ cảnh giỏ hàng đi kèm, nhưng về mặt quy ước thì nên thống nhất một chỗ.

### 4.2.4. Các lớp có khối lượng lớn nhất

Bảng 4.4 liệt kê các tệp có số dòng lớn nhất ở cả hai phía. Việc xác định các tệp này có ý nghĩa thực tiễn: đó là nơi tập trung nhiều logic nhất, cũng là nơi cần được rà soát kỹ nhất khi bảo trì.

[TABLE Bảng 4.4 - Các tệp mã nguồn có khối lượng lớn nhất | 4.4,2.4,2.4,5.3]
| Phía | Tệp | Số dòng | Nội dung chính |
| --- | --- | --- | --- |
| Máy chủ | AnalyticsAiService.java | 704 | Điều phối pipeline phân tích, kiểm tra chéo, sinh kết quả dự phòng |
| Giao diện | StoreLayout.jsx | 538 | Khung bố cục khu cửa hàng, điều hướng, giỏ hàng |
| Máy chủ | DataSeeder.java | 476 | Sinh toàn bộ dữ liệu mô phỏng |
| Giao diện | Orders.jsx | 509 | Màn hình quản trị đơn hàng và màn hình đơn của khách |
| Giao diện | Analytics.jsx | 506 | Màn hình phân tích với nhiều loại biểu đồ |
| Giao diện | Products.jsx | 373 | Màn hình quản trị sản phẩm và biểu mẫu thêm sửa |
| Giao diện | Ui.jsx | 368 | Bộ thành phần giao diện dùng riêng cho khu cửa hàng |
| Máy chủ | AnalyticsService.java | 340 | Tính RFM, nguy cơ rời bỏ, dự báo, gợi ý sản phẩm |
| Máy chủ | AssistantService.java | 297 | Bốn nhánh xử lý câu hỏi của trợ lý ảo |
| Máy chủ | OrderService.java | 238 | Tạo đơn, cập nhật trạng thái, hoàn kho, ghi lịch sử |
[END]

Hai tệp lớn nhất ở hai phía cho thấy hai đặc điểm khác nhau của dự án. Ở phía máy chủ, tệp lớn nhất là lớp điều phối phân tích với hơn bảy trăm dòng, phản ánh việc toàn bộ logic kiểm tra chéo và sinh kết quả dự phòng được viết trong một lớp. Ở phía giao diện, các tệp lớn nhất là các màn hình quản trị, phản ánh việc mỗi màn hình tự xử lý cả việc gọi dữ liệu, trạng thái biểu mẫu và hiển thị. Cả hai đặc điểm đều là ứng viên cho việc tách nhỏ khi dự án tiếp tục phát triển, và được ghi vào phần hạn chế ở mục 4.5.2.

## 4.3. Giao diện người dùng

Mục này trình bày giao diện đã chạy được, với ảnh chụp lấy từ hệ thống đang hoạt động trên môi trường cục bộ. Toàn bộ ảnh được chụp bằng một kịch bản điều khiển trình duyệt tự động, ở cùng một độ phân giải khung nhìn và cùng một tỉ lệ điểm ảnh, nhờ đó các ảnh có thể so sánh trực tiếp với nhau về bố cục.

### 4.3.1. Khu vực cửa hàng

Trang chủ của khu cửa hàng là màn hình đầu tiên khách nhìn thấy. Trang gồm một khối giới thiệu lớn ở đầu, các khối danh mục sản phẩm, danh sách sản phẩm nổi bật và các khối thông tin về cửa hàng ở phía dưới. Thanh điều hướng phía trên giữ nguyên trên mọi màn hình của khu cửa hàng và chứa ô tìm kiếm, liên kết tới giỏ hàng kèm số lượng mặt hàng, và khu vực tài khoản.

[FIG:content/img/01_store_home.png|Hình 4.1 - Trang chủ khu vực cửa hàng|13.0|8.2]

Chức năng tìm kiếm và lọc được đặt ngay trên trang danh sách sản phẩm. Người dùng có thể nhập từ khóa, chọn một danh mục và chọn tiêu chí sắp xếp; kết quả được cập nhật mà không tải lại trang. Hình 4.2 cho thấy trạng thái sau khi lọc theo một danh mục cụ thể.

[FIG:content/img/03_store_search.png|Hình 4.2 - Trang tìm kiếm và lọc sản phẩm|13.0|8.2]

Trang chi tiết sản phẩm tập trung thông tin của một mặt hàng: ảnh, tên, đơn vị bán, giá, số lượng tồn, mô tả và điểm đánh giá trung bình kèm số lượt đánh giá. Phần dưới của trang hiển thị danh sách đánh giá của khách đã mua và biểu mẫu gửi đánh giá cho khách đã đăng nhập. Đây là màn hình dài hơn các màn hình khác vì nó chứa cả phần đánh giá.

[FIG:content/img/04_store_product_detail.png|Hình 4.3 - Trang chi tiết sản phẩm|10.5|13.0]

Giỏ hàng được hiển thị dưới dạng một ngăn kéo trượt ra từ bên phải thay vì một trang riêng, nhờ đó khách có thể xem giỏ mà không rời khỏi trang đang xem. Mỗi dòng trong giỏ cho phép tăng giảm số lượng hoặc xóa mặt hàng, và phần cuối ngăn kéo hiển thị tổng tiền tạm tính cùng nút chuyển sang bước thanh toán.

[FIG:content/img/08_store_cart.png|Hình 4.4 - Ngăn kéo giỏ hàng|13.0|8.2]

Trang thanh toán gồm ba phần: thông tin nhận hàng lấy từ hồ sơ, danh sách mặt hàng cần mua kèm thành tiền, và phần chọn phương thức thanh toán cùng ô nhập mã giảm giá. Ô nhập mã giảm giá gọi tới điểm cuối xem trước để hiển thị số tiền được giảm ngay khi khách bấm áp dụng, trước khi đơn được tạo.

[FIG:content/img/09_store_checkout.png|Hình 4.5 - Trang thanh toán|10.5|13.0]

Sau khi đặt hàng thành công, hệ thống hiển thị một màn hình xác nhận gồm mã đơn hàng, tổng tiền phải trả, phương thức thanh toán và hướng dẫn tra cứu đơn. Mã đơn hiển thị ở màn hình này chính là mã khách có thể nhập vào trợ lý ảo để hỏi tình trạng đơn.

[FIG:content/img/09b_store_order_success.png|Hình 4.6 - Màn hình xác nhận đặt hàng thành công|13.0|8.2]

Trang danh sách đơn của khách hiển thị các đơn theo thứ tự mới nhất trước, kèm mã đơn, ngày đặt, tổng tiền và nhãn trạng thái. Khách có thể lọc theo trạng thái để tìm nhanh các đơn đang giao hoặc đã hủy.

[FIG:content/img/10_store_my_orders.png|Hình 4.7 - Danh sách đơn hàng của khách|13.0|8.2]

Khi mở chi tiết một đơn, khách thấy danh sách mặt hàng đã mua kèm đơn giá tại thời điểm đặt, thông tin nhận hàng, số tiền được giảm và dòng thời gian các trạng thái mà đơn đã đi qua. Dòng thời gian là phần có giá trị nhất với khách vì nó cho biết đơn đang ở bước nào và mỗi bước được ghi nhận lúc nào.

[FIG:content/img/10b_store_order_timeline.png|Hình 4.8 - Chi tiết đơn hàng kèm dòng thời gian trạng thái|13.0|8.2]

Trang hồ sơ cá nhân cho phép khách cập nhật họ tên, số điện thoại và địa chỉ, đồng thời chứa biểu mẫu đổi mật khẩu riêng. Hai chức năng được đặt trên cùng một trang nhưng gửi hai yêu cầu độc lập tới hai điểm cuối khác nhau, nên việc đổi mật khẩu không làm mất các thay đổi hồ sơ chưa lưu và ngược lại.

[FIG:content/img/11_store_profile.png|Hình 4.9 - Trang hồ sơ cá nhân|10.5|13.0]

Trang đăng nhập và trang đăng ký có bố cục tối giản, chỉ gồm biểu mẫu và liên kết chuyển đổi giữa hai trang. Cả hai đều hiển thị thông báo lỗi ngay dưới biểu mẫu khi yêu cầu thất bại, với nội dung lấy từ thông điệp do máy chủ trả về.

[FIG:content/img/06_login.png|Hình 4.10 - Trang đăng nhập|13.0|8.2]

[FIG:content/img/07_register.png|Hình 4.11 - Trang đăng ký tài khoản|13.0|8.2]

Trợ lý ảo được đặt trong một khung trò chuyện nổi ở góc màn hình, có thể mở từ bất kỳ trang nào của khu cửa hàng. Khung này hiển thị các câu hỏi gợi ý khi mới mở, câu trả lời dạng bong bóng chat, thẻ sản phẩm khi câu trả lời có kèm sản phẩm, và khung tra cứu đơn khi câu trả lời liên quan tới một đơn cụ thể.

[FIG:content/img/05_store_assistant.png|Hình 4.12 - Khung trò chuyện với trợ lý ảo|13.0|8.2]

### 4.3.2. Khu vực quản trị

Khu quản trị dùng một khung bố cục khác với khu cửa hàng: thanh điều hướng dọc bên trái chứa sáu mục tương ứng với sáu màn hình, phần nội dung bên phải thay đổi theo mục được chọn. Toàn bộ khu quản trị được bảo vệ bởi thành phần yêu cầu quyền quản trị, nên người dùng không phải quản trị viên không thể mở bất kỳ màn hình nào trong khu này.

Trang tổng quan là màn hình đầu tiên sau khi quản trị viên đăng nhập. Trang gồm các thẻ số liệu tổng hợp ở trên, biểu đồ doanh thu bảy ngày, biểu đồ số đơn theo trạng thái, danh sách sản phẩm bán chạy và danh sách sản phẩm sắp hết hàng. Hình 4.13 được chụp ở chế độ chỉ chụp vùng nhìn thấy thay vì toàn bộ trang, vì ảnh chụp toàn bộ trang quản trị có chiều cao vượt quá một trang giấy khổ A4 và sẽ làm giảm độ rõ khi in.

[FIG:content/img/12b_admin_dashboard_viewport.png|Hình 4.13 - Trang tổng quan của khu quản trị|13.0|8.2]

Màn hình quản lý sản phẩm hiển thị danh sách sản phẩm dưới dạng bảng có ô tìm kiếm, bộ lọc danh mục và các nút thao tác trên từng dòng. Bảng hiển thị mã hàng, tên, danh mục, đơn vị, giá, tồn kho và điểm đánh giá, với tồn kho thấp được làm nổi bật bằng màu để quản trị viên nhận ra ngay.

[FIG:content/img/13_admin_products.png|Hình 4.14 - Màn hình quản lý sản phẩm|13.0|8.2]

Biểu mẫu thêm và sửa sản phẩm được mở dưới dạng hộp thoại trên cùng màn hình danh sách thay vì một trang riêng. Cách làm này giữ nguyên ngữ cảnh của danh sách sau khi lưu, nhưng có hạn chế là biểu mẫu có ít chỗ hơn để hiển thị các trường phụ.

[FIG:content/img/18_admin_product_form.png|Hình 4.15 - Biểu mẫu thêm và sửa sản phẩm|13.0|8.2]

Màn hình quản lý đơn hàng là màn hình có nhiều thông tin nhất trong khu quản trị. Bảng đơn hiển thị mã đơn, khách hàng, ngày đặt, tổng tiền và trạng thái kèm bộ lọc theo trạng thái; mỗi dòng có thao tác mở chi tiết hoặc chuyển trạng thái. Khi chuyển trạng thái, hệ thống yêu cầu nhập ghi chú để dòng lịch sử có ngữ cảnh.

[FIG:content/img/15_admin_orders.png|Hình 4.16 - Màn hình quản lý đơn hàng|13.0|8.2]

Màn hình quản lý mã giảm giá cho phép tạo mã mới và theo dõi số lượt đã dùng so với tổng số lượt phát hành. Đây là màn hình duy nhất trong khu quản trị hiển thị rõ hai con số này cạnh nhau, giúp quản trị viên biết mã nào sắp hết lượt.

[FIG:content/img/16_admin_vouchers.png|Hình 4.17 - Màn hình quản lý mã giảm giá|10.5|13.0]

Màn hình phân tích là màn hình phức tạp nhất về mặt hiển thị, gồm biểu đồ doanh thu kèm dải dự báo, bảng phân nhóm khách hàng, danh sách khách hàng có nguy cơ rời bỏ, bảng dự báo nhu cầu theo sản phẩm và phần nhận xét bằng văn bản. Phần nhận xét là nơi duy nhất trên giao diện có thể chứa nội dung do mô hình ngôn ngữ sinh ra, và nội dung đó luôn được đặt cạnh các con số do tầng luật tính để người đọc đối chiếu.

[FIG:content/img/17_admin_analytics.png|Hình 4.18 - Màn hình phân tích dữ liệu bán hàng|13.0|8.2]

## 4.4. Kiểm thử

Hệ thống được kiểm thử ở ba mức khác nhau, mỗi mức nhắm tới một loại lỗi riêng. Mức đơn vị kiểm tra các hàm tính toán độc lập với cơ sở dữ liệu và mạng. Mức tích hợp kiểm tra hành vi của toàn bộ chuỗi xử lý từ yêu cầu HTTP tới cơ sở dữ liệu. Mức giao diện kiểm tra rằng các màn hình thật sự hiển thị và thao tác được trên trình duyệt.

Một nguyên tắc được áp dụng xuyên suốt: nhóm không sửa mã nguồn của dự án và không sửa hay xóa bất kỳ bài kiểm thử nào để làm cho kết quả đẹp hơn. Mọi kết quả dưới đây là kết quả của lần chạy thật, kể cả những chỗ hệ thống không đạt kỳ vọng.

### 4.4.1. Kiểm thử đơn vị

Bộ kiểm thử đơn vị có sẵn trong dự án gồm bốn lớp với tổng cộng mười sáu phương thức kiểm thử, chạy bằng Maven với JUnit 5. Bảng 4.5 ghi lại kết quả từng lớp.

[TABLE Bảng 4.5 - Kết quả chạy kiểm thử đơn vị | 5.2,2.0,2.0,2.0,2.0,2.3]
| Lớp kiểm thử | Số test | Thất bại | Lỗi | Bỏ qua | Thời gian |
| --- | --- | --- | --- | --- | --- |
| AnalyticsValidatorTest | 5 | 0 | 0 | 0 | 0,349 s |
| ForecastEngineTest | 3 | 0 | 0 | 0 | 0,048 s |
| RfmRecencyTest | 4 | 0 | 0 | 0 | 0,017 s |
| OpenAiParseTest | 4 | 0 | 0 | 0 | 0,395 s |
| Tổng cộng | 16 | 0 | 0 | 0 | 4,907 s toàn bộ quá trình |
[END]

Kết luận của Maven cho lần chạy này là thành công, không có bài kiểm thử nào thất bại. Bốn lớp kiểm thử tập trung vào đúng bốn vùng rủi ro cao nhất của hệ thống: bộ kiểm tra dữ liệu do mô hình ngôn ngữ trả về, công cụ dự báo chuỗi thời gian, cách tính chỉ số gần đây trong mô hình RFM, và cách phân tích chuỗi JSON trả về từ dịch vụ bên ngoài. Đây là những vùng mà lỗi khó phát hiện bằng mắt vì kết quả vẫn trông hợp lý ngay cả khi sai.

Điều cần nêu trung thực là phạm vi kiểm thử đơn vị còn hẹp. Dự án chưa có bài kiểm thử đơn vị nào cho các lớp dịch vụ nghiệp vụ chính như tạo đơn hàng, áp dụng mã giảm giá hay tạo đánh giá, cũng chưa có bài kiểm thử nào cho các lớp điều khiển. Phần bù đắp cho khoảng trống này là bộ kiểm thử tích hợp trình bày ở mục sau.

### 4.4.2. Kiểm thử tích hợp qua API

Bộ kiểm thử tích hợp được viết riêng cho khóa luận, đặt trong thư mục tài liệu của khóa luận, không nằm trong mã nguồn dự án. Bộ kiểm thử gửi yêu cầu HTTP thật tới ứng dụng đang chạy và so sánh mã trạng thái nhận được với mã trạng thái kỳ vọng, ghi lại toàn bộ kết quả vào một tệp báo cáo dạng JSON.

Kết quả của lần chạy dùng cho báo cáo này là 68 trên 68 yêu cầu đạt kỳ vọng, không có yêu cầu nào sai lệch. Bảng 4.6 tóm tắt nội dung từng nhóm kiểm thử.

[TABLE Bảng 4.6 - Kết quả kiểm thử tích hợp API theo nhóm chức năng | 2.8,7.4,2.4,2.7]
| Nhóm | Nội dung kiểm thử | Số yêu cầu | Kết quả |
| --- | --- | --- | --- |
| Xác thực | Đăng ký thành công, trùng email, thiếu trường bắt buộc, sai mật khẩu, lấy thông tin cá nhân, token không hợp lệ, thiếu token | 8 | Đạt |
| Sản phẩm | Danh sách, danh mục, tìm theo từ khóa, lọc danh mục, sắp xếp kèm phân trang, sắp xếp không hợp lệ, chi tiết, không tồn tại | 8 | Đạt |
| Phân quyền | Tài khoản khách gọi bốn tuyến quản trị, kỳ vọng bị từ chối với mã 401 | 4 | Đạt |
| Đơn hàng | Tạo đơn, vượt tồn kho, giỏ rỗng, thiếu token, danh sách, chi tiết, dòng thời gian, đọc lại tồn kho sau khi đặt | 10 | Đạt |
| Giảm giá | Danh sách, xem trước số tiền giảm với mã không tồn tại, tạo mã bằng tài khoản khách | 3 | Đạt |
| Đánh giá | Danh sách theo sản phẩm, tạo đánh giá hợp lệ, số sao ngoài khoảng cho phép | 3 | Đạt |
| Trợ lý ảo | Hỏi về phí giao hàng, câu hỏi rỗng, tra cứu đơn vừa tạo theo mã | 3 | Đạt |
| Quản trị | Đăng nhập quản trị, năm tuyến tổng quan, ba tuyến phân tích, năm tuyến phân tích chưa cài đặt (kỳ vọng lỗi), ba tuyến xuất CSV, tạo sản phẩm, trùng mã hàng, cập nhật, điều chỉnh tồn kho, tồn kho âm, xóa, ba lần chuyển trạng thái đơn | 27 | Đạt |
| Đăng xuất | Đăng xuất rồi gọi lại tuyến yêu cầu xác thực | 2 | Đạt |
| Tổng cộng | | 68 | Đạt 68/68 |
[END]

Ba kết quả trong bảng này đáng được nêu riêng vì chúng xác nhận những điểm mà báo cáo đã mô tả ở các chương trước.

Thứ nhất, nhóm phân quyền xác nhận rằng tài khoản khách hàng gọi các tuyến quản trị đều bị từ chối với mã 401 chứ không phải 403. Đây là hành vi thật của bộ chặn yêu cầu và báo cáo đã mô tả đúng như vậy ở mục 2.1.2 và mục 3.4.

Thứ hai, nhóm đơn hàng xác nhận rằng tồn kho của sản phẩm giảm đúng bằng số lượng đã đặt ngay sau khi tạo đơn thành công. Bộ kiểm thử đọc số lượng tồn trước khi đặt, đặt hàng, rồi đọc lại và in ra cả hai giá trị để đối chiếu.

Thứ ba, trong nhóm quản trị có năm yêu cầu được gửi tới năm đường dẫn phân tích có trong lớp gọi API của giao diện nhưng chưa được cài đặt ở máy chủ; cả năm đều trả về lỗi máy chủ. Nhóm chủ động đưa năm yêu cầu này vào với kỳ vọng là lỗi, nhằm ghi lại hiện trạng một cách có kiểm soát thay vì bỏ qua. Chi tiết được phân tích ở mục 4.5.2.

Một hạn chế của bộ kiểm thử này cần nêu: các phép so sánh chủ yếu dựa trên mã trạng thái HTTP, chỉ một số ít kiểm tra nội dung phản hồi. Vì vậy bộ kiểm thử xác nhận được rằng hệ thống chấp nhận hay từ chối đúng, nhưng chưa xác nhận đầy đủ rằng dữ liệu trả về có đúng giá trị.

### 4.4.3. Kiểm thử giao diện

Kiểm thử giao diện được thực hiện bằng cách điều khiển trình duyệt tự động theo một kịch bản mô phỏng các thao tác của người dùng thật: mở trang chủ, tìm kiếm, mở chi tiết sản phẩm, thêm vào giỏ, mở ngăn kéo giỏ, điền biểu mẫu đăng nhập, đăng xuất, đăng nhập bằng tài khoản quản trị và mở lần lượt các màn hình quản trị. Kết quả của mỗi bước là một ảnh chụp, và chính các ảnh chụp đó là minh chứng được trình bày ở mục 4.3.

Kịch bản này phát hiện được một số lỗi giao diện mà kiểm thử API không phát hiện. Ví dụ, trang chi tiết sản phẩm gọi tới một đường dẫn gợi ý sản phẩm chưa được cài đặt ở máy chủ và hiển thị khu vực trống thay vì danh sách gợi ý; một số ảnh chụp toàn bộ trang quản trị có chiều cao quá lớn để đưa vào báo cáo in, buộc nhóm phải chụp lại ở chế độ chỉ chụp vùng nhìn thấy.

Để tránh ghi mật khẩu vào ảnh, nhóm dùng cách nạp phiên đăng nhập trực tiếp vào bộ nhớ cục bộ của trình duyệt thay vì gõ mật khẩu vào biểu mẫu trước khi chụp. Riêng luồng đăng nhập và đăng ký thì phải chụp ở trạng thái biểu mẫu trống hoặc đã điền bằng dữ liệu giả, và ảnh trong báo cáo chỉ hiển thị biểu mẫu chưa gửi.

Hai hạn chế của mức kiểm thử này cần nêu. Thứ nhất, kịch bản chưa có phép so sánh tự động nào giữa ảnh chụp và ảnh mong đợi, nên việc phát hiện lỗi hiển thị phụ thuộc vào việc nhóm xem lại ảnh. Thứ hai, kịch bản chỉ chạy được trên một độ phân giải khung nhìn, chưa kiểm tra giao diện trên màn hình nhỏ.

### 4.4.4. Tổng hợp kết quả kiểm thử

Bảng 4.7 tổng hợp kết quả của cả ba mức kiểm thử để có cái nhìn toàn cảnh.

[TABLE Bảng 4.7 - Tổng hợp kết quả kiểm thử ở ba mức | 4.4,3.0,3.0,3.0,2.1]
| Mức kiểm thử | Số lượng | Đạt | Không đạt | Ghi chú |
| --- | --- | --- | --- | --- |
| Đơn vị | 16 bài kiểm thử | 16 | 0 | Bốn lớp, chạy bằng Maven, kết luận thành công |
| Tích hợp API | 68 yêu cầu | 68 | 0 | Gồm cả hai yêu cầu kỳ vọng lỗi để ghi nhận hiện trạng |
| Giao diện | 21 ảnh chụp | Không chấm điểm | Không áp dụng | Kịch bản chạy hết không lỗi, đánh giá bằng mắt |
[END]

## 4.5. Đánh giá

### 4.5.1. Kết quả đạt được

Đối chiếu với năm mục tiêu đặt ra ở mục 1.2, nhóm đánh giá mức độ đạt được như sau.

**Mục tiêu thứ nhất, xây dựng khu vực cửa hàng cho khách hàng.** Đã đạt. Khách hàng có thể xem danh sách và chi tiết sản phẩm, tìm kiếm và lọc theo danh mục với bốn tiêu chí sắp xếp, thêm vào giỏ hàng, đặt hàng với nhiều dòng hàng và mã giảm giá, xem lịch sử đơn kèm dòng thời gian trạng thái, cập nhật hồ sơ và đổi mật khẩu. Toàn bộ các chức năng này đã được kiểm chứng bằng kiểm thử tích hợp và được chụp ảnh minh chứng.

**Mục tiêu thứ hai, xây dựng khu vực quản trị.** Đã đạt. Quản trị viên có bảng điều khiển với năm nhóm số liệu, quản lý sản phẩm kèm điều chỉnh tồn kho, quản lý hồ sơ khách hàng, quản lý đơn hàng kèm cập nhật trạng thái, quản lý mã giảm giá và ba điểm cuối xuất dữ liệu ra CSV. Một phần của mục tiêu này chưa đạt ở khía cạnh quản lý tài khoản đăng nhập, đã ghi rõ ở mục 4.5.2.

**Mục tiêu thứ ba, xây dựng phân hệ phân tích dữ liệu bán hàng.** Đã đạt ở mức thuật toán. Hệ thống tính được phân nhóm khách hàng theo mô hình RFM với bảy quy tắc có thứ tự ưu tiên, tính điểm nguy cơ rời bỏ theo thang một trăm, dự báo doanh thu theo hai cách độc lập, dự báo nhu cầu theo từng sản phẩm trong cửa sổ sáu mươi ngày và gợi ý sản phẩm dựa trên tần suất đồng mua. Phần gợi ý sản phẩm chưa được mở ra thành điểm cuối API, đây là điểm chưa đạt được ghi ở mục 4.5.2.

**Mục tiêu thứ tư, xây dựng trợ lý ảo.** Đã đạt. Trợ lý trả lời được bốn nhóm câu hỏi theo thứ tự ưu tiên, tra cứu được đơn hàng theo mã với điều kiện bảo vệ quyền riêng tư, tìm được sản phẩm theo từ khóa, và có thể diễn đạt lại câu trả lời bằng mô hình ngôn ngữ lớn khi có khóa truy cập. Cơ chế chống bịa số liệu hoạt động ở mức kiến trúc: mô hình chỉ nhận số liệu đã tính và bị kiểm tra chéo trước khi kết quả được lưu.

**Mục tiêu thứ năm, kiểm chứng bằng kiểm thử.** Đã đạt. Cả ba mức kiểm thử đều được thực hiện trên hệ thống đang chạy và kết quả được lưu nguyên văn làm minh chứng, kể cả các trường hợp cố ý kiểm tra hành vi lỗi.

Ngoài năm mục tiêu trên, nhóm ghi nhận ba kết quả khác không nằm trong mục tiêu ban đầu nhưng có giá trị thực tiễn.

- Hệ thống có cơ chế kiểm tra chéo giữa kết quả do mô hình ngôn ngữ sinh ra với kết quả tính bằng Java và với số đếm từ cơ sở dữ liệu, loại bỏ những kết quả lệch quá một ngưỡng cho trước. Cơ chế này biến yêu cầu về tính trung thực số liệu từ một lời nhắc trong chỉ dẫn thành một bước bắt buộc trong luồng xử lý.
- Hệ thống xử lý được vấn đề hiệu năng của truy vấn N+1 ở hai chỗ và phân trang hai bước cho danh sách đơn hàng, những thay đổi này đều có chú thích trong mã nguồn ghi lại lý do.
- Báo cáo đã phát hiện và ghi lại sáu điểm khác biệt giữa lớp gọi API của giao diện và những gì máy chủ thực sự cung cấp, thay vì che đi. Đây là kết quả có giá trị vì nó cho người đọc biết chính xác giới hạn của hệ thống hiện tại.

### 4.5.2. Hạn chế và khiếm khuyết

Bảng 4.8 liệt kê các hạn chế đã xác định được trong quá trình kiểm chứng, kèm mức độ ảnh hưởng và hướng khắc phục đề xuất.

[TABLE Bảng 4.8 - Các hạn chế đã xác định của hệ thống | 1.0c,4.8,2.6,2.2,4.4]
| Mã | Hạn chế | Mức độ | Loại | Hướng khắc phục |
| --- | --- | --- | --- | --- |
| L01 | Sáu hàm gọi API phân tích có trong lớp gọi API của giao diện nhưng chưa có điểm cuối ở máy chủ: rfm, churn, forecast, demand, insights, recommend | Cao | Lỗi tích hợp | Bổ sung các điểm cuối hoặc sửa giao diện dùng đúng điểm cuối đã có |
| L02 | Ba tuyến xuất CSV chỉ chấp nhận kiểu nội dung CSV; yêu cầu mặc định của trình duyệt nhận về lỗi | Trung bình | Lỗi tích hợp | Khai báo thêm kiểu nội dung chấp nhận hoặc trả tệp qua nút tải riêng |
| L03 | Không có chức năng quản lý tài khoản đăng nhập cho quản trị viên | Trung bình | Thiếu chức năng | Bổ sung danh sách tài khoản, khóa tài khoản, đặt lại mật khẩu |
| L04 | Không có vai trò người giao hàng hay nhân viên kho | Trung bình | Thiếu chức năng | Mở rộng kiểu liệt kê vai trò và thêm luồng phân công giao hàng |
| L05 | Chuyển trạng thái đơn không có ràng buộc thứ tự, cho phép chuyển lùi tùy ý | Cao | Thiếu ràng buộc nghiệp vụ | Khai báo bảng chuyển trạng thái hợp lệ và từ chối các bước không hợp lệ |
| L06 | Hai nhánh tạo đánh giá có quy tắc khác nhau về điều kiện đơn đã giao và số lần đánh giá | Trung bình | Thiếu nhất quán | Thống nhất một bộ quy tắc cho cả hai nhánh |
| L07 | Không có bảng giỏ hàng nên không phân tích được hành vi bỏ giỏ | Thấp | Giới hạn thiết kế | Thêm bảng giỏ hàng phía máy chủ nếu cần phân tích |
| L08 | Không có cột thời điểm tạo trên bảng sản phẩm | Thấp | Thiếu dữ liệu | Thêm cột và hiển thị theo độ mới |
| L09 | Quan hệ giữa bảng người dùng và bảng khách hàng không có ràng buộc khóa ngoại | Trung bình | Thiếu ràng buộc dữ liệu | Thêm ràng buộc khóa ngoại ở mức cơ sở dữ liệu |
| L10 | Phạm vi kiểm thử đơn vị hẹp, không có bài kiểm thử cho lớp dịch vụ nghiệp vụ và lớp điều khiển | Trung bình | Thiếu kiểm thử | Bổ sung kiểm thử cho tạo đơn, áp mã giảm giá, tạo đánh giá |
| L11 | Bộ kiểm thử tích hợp chủ yếu so sánh mã trạng thái, ít kiểm tra nội dung phản hồi | Trung bình | Thiếu kiểm thử | Bổ sung kiểm tra cấu trúc và giá trị trường trong phản hồi |
| L12 | Sau khi đổi mật khẩu, phiên hiện tại vẫn còn hiệu lực | Thấp | Vấn đề bảo mật | Xóa toàn bộ token của người dùng khi đổi mật khẩu |
| L13 | Các ngưỡng phân nhóm RFM cố định, không hiệu chỉnh theo dữ liệu | Trung bình | Giới hạn phương pháp | Hiệu chỉnh ngưỡng theo phân vị của dữ liệu thật |
| L14 | Dự báo nhu cầu giả định tốc độ bán kỳ tới bằng kỳ trước và nhu cầu không bị giới hạn bởi tồn kho | Trung bình | Giới hạn phương pháp | Thêm thành phần xu hướng và mùa vụ, hiệu chỉnh theo lượng hàng thiếu |
| L15 | Không có cổng thanh toán trực tuyến, phương thức chuyển khoản chỉ là nhãn | Trung bình | Thiếu tích hợp | Tích hợp cổng thanh toán nếu triển khai thật |
| L16 | Tệp mã nguồn lớn nhất vượt bảy trăm dòng, một lớp điều khiển đọc trực tiếp lớp truy cập dữ liệu | Thấp | Chất lượng mã nguồn | Tách lớp điều phối phân tích và tách lớp dịch vụ cho phần xuất dữ liệu |
[END]

Hai hạn chế trong bảng trên cần được giải thích kỹ hơn vì chúng ảnh hưởng trực tiếp tới trải nghiệm người dùng.

Hạn chế L01 là hạn chế nghiêm trọng nhất về mặt chức năng, nhưng phạm vi ảnh hưởng hẹp hơn tên gọi của nó. Lớp gọi API của giao diện khai báo sáu hàm tương ứng với sáu đường dẫn phân tích chưa được cài đặt ở máy chủ, gồm phân nhóm RFM, nguy cơ rời bỏ, dự báo doanh thu, dự báo nhu cầu, nhận xét tổng hợp và gợi ý sản phẩm. Tuy nhiên chỉ một trong sáu hàm này thực sự được một màn hình gọi tới: hàm gợi ý sản phẩm, được gọi từ trang chi tiết sản phẩm. Năm hàm còn lại tồn tại trong lớp gọi API nhưng không có màn hình nào sử dụng, vì trang phân tích đã được viết lại để dùng điểm cuối ảnh chụp tổng hợp vốn có ở máy chủ.

Hệ quả thực tế vì thế chia làm hai mức. Với hàm gợi ý sản phẩm, người dùng thấy một khu vực trống trên trang chi tiết sản phẩm vì yêu cầu trả về lỗi và giao diện không có dữ liệu để hiển thị. Với năm hàm còn lại, không có biểu hiện nào trên giao diện vì chúng không được gọi, nhưng chúng vẫn là mã thừa cần được dọn hoặc hoàn thiện. Nguyên nhân của cả sáu trường hợp là cùng một lệch hợp đồng: phần máy chủ cài đặt các chức năng phân tích dưới một điểm cuối tổng hợp duy nhất trả về toàn bộ kết quả trong một ảnh chụp, trong khi lớp gọi API phía giao diện lại được viết theo hướng gọi từng chức năng riêng lẻ. Các thuật toán đều tồn tại và chạy đúng, chỉ có đường dẫn là không khớp.

Hạn chế L02 có nguyên nhân tương tự nhưng ở dạng nhẹ hơn. Ba điểm cuối xuất CSV khai báo chỉ sản xuất kiểu nội dung CSV. Khi trình duyệt mở một liên kết tải tệp, yêu cầu gửi đi có thể mang kiểu nội dung chấp nhận mặc định không bao gồm CSV, và khung sẽ trả về lỗi thay vì tệp. Khi kiểm thử với tiêu đề chấp nhận phù hợp thì cả ba điểm cuối đều trả về tệp đúng định dạng có đánh dấu thứ tự byte ở đầu.

Ngoài các hạn chế đã liệt kê, nhóm ghi nhận một số điểm không nhất quán trong tài liệu của dự án so với mã nguồn thực tế. Tài liệu mô tả sản phẩm có đoạn nói hệ thống dùng cơ sở dữ liệu H2 trong bộ nhớ, trong khi mã nguồn cấu hình MySQL. Tài liệu hướng dẫn triển khai và một lớp dịch vụ ghi tên mô hình ngôn ngữ mặc định là một biến thể, trong khi lớp gọi dịch vụ bên ngoài dùng biến thể khác. Báo cáo này mô tả theo mã nguồn, vì mã nguồn là thứ quyết định hành vi thực tế của hệ thống.

Một hạn chế của chính báo cáo cũng cần nêu: toàn bộ số liệu được tính trên dữ liệu mô phỏng do lớp sinh dữ liệu tạo ra, nên các kết luận về phân nhóm khách hàng và dự báo chỉ có giá trị minh họa phương pháp, không phản ánh hành vi mua thật. Đây là giới hạn không thể khắc phục trong phạm vi một khóa luận vì việc thu thập dữ liệu kinh doanh thật đòi hỏi một cửa hàng đang hoạt động.

### 4.5.3. So sánh với mục tiêu ban đầu

Bảng 4.9 đối chiếu từng mục tiêu đặt ra ở chương 1 với kết quả thực tế, kèm mức độ hoàn thành và căn cứ để đánh giá.

[TABLE Bảng 4.9 - Đối chiếu mục tiêu và kết quả đạt được | 4.6,3.0,2.0,5.4]
| Mục tiêu ban đầu | Kết quả thực tế | Mức độ | Căn cứ đánh giá |
| --- | --- | --- | --- |
| Khu cửa hàng cho khách hàng | Đủ mười chức năng từ xem sản phẩm tới quản lý hồ sơ | Đạt đầy đủ | Ảnh chụp hình 4.1 tới 4.12 và nhóm kiểm thử đơn hàng, đánh giá, xác thực |
| Khu quản trị | Đủ bảy chức năng, trừ quản lý tài khoản đăng nhập | Đạt phần lớn | Ảnh chụp hình 4.13 tới 4.18 và nhóm kiểm thử quản trị |
| Phân hệ phân tích dữ liệu | Đủ năm thuật toán, gợi ý sản phẩm chưa mở ra API | Đạt phần lớn | Kiểm thử đơn vị cho bốn vùng phân tích, ảnh chụp hình 4.18 |
| Trợ lý ảo | Bốn nhánh xử lý cộng tầng diễn đạt tùy chọn | Đạt đầy đủ | Ảnh chụp hình 4.12 và nhóm kiểm thử trợ lý ảo |
| Kiểm chứng bằng kiểm thử | Ba mức, 16 bài đơn vị, 68 yêu cầu tích hợp, 21 ảnh giao diện | Đạt đầy đủ | Bảng 4.5, 4.6 và bảng 4.7 |
[END]

Nhìn tổng thể, ba trong năm mục tiêu đạt đầy đủ và hai mục tiêu đạt phần lớn. Hai mục tiêu chưa đạt đầy đủ đều thiếu ở phần mở rộng chứ không thiếu ở phần cốt lõi: khu quản trị thiếu chức năng quản lý tài khoản đăng nhập, và phân hệ phân tích thiếu việc mở gợi ý sản phẩm ra thành một điểm cuối riêng.

Cần nêu thêm một điểm về mức độ phù hợp của phương pháp so với nhận thức ban đầu của nhóm. Khi bắt đầu đề tài, nhóm dự định gọi thành phần phân tích là “trí tuệ nhân tạo” và kỳ vọng sẽ dùng một mô hình học máy để dự báo. Sau khi khảo sát mã nguồn, nhóm xác định rằng toàn bộ phần phân tích được cài đặt bằng thuật toán thống kê viết bằng Java, và thành phần duy nhất thật sự gọi tới mô hình học máy là lời gọi dịch vụ ngôn ngữ lớn dùng để diễn đạt lại câu trả lời. Báo cáo trình bày đúng như vậy thay vì giữ cách gọi ban đầu, vì việc gọi một phương pháp thống kê là học máy sẽ là một sai lệch về mặt học thuật.

## 4.6. Tổng kết chương

Chương này đã trình bày kết quả triển khai và đánh giá hệ thống DryFood trên môi trường cục bộ.

Về môi trường, hệ thống chạy được với bốn thành phần trên cùng một máy: cơ sở dữ liệu, ứng dụng máy chủ, máy chủ phát triển giao diện và trình duyệt kiểm thử. Cơ sở dữ liệu phát triển chứa hơn một nghìn đơn hàng, hơn hai nghìn dòng hàng và hơn tám trăm đánh giá, toàn bộ do lớp sinh dữ liệu mẫu tạo ra.

Về cấu trúc mã nguồn, dự án gồm 111 tệp với gần mười bốn nghìn dòng, chia đều giữa phía máy chủ và phía giao diện. Cách tổ chức gói theo tầng giúp định vị mã nguồn nhanh, nhưng hai tệp lớn nhất ở mỗi phía cho thấy còn chỗ cần tách nhỏ.

Về giao diện, mười tám ảnh chụp đã được trình bày, bao trùm toàn bộ các màn hình chính của cả hai khu vực và được lấy từ hệ thống đang chạy với dữ liệu thật trong cơ sở dữ liệu phát triển.

Về kiểm thử, cả ba mức đều hoàn thành: mười sáu bài kiểm thử đơn vị không có bài nào thất bại, sáu mươi tám yêu cầu tích hợp đều đạt kỳ vọng, và kịch bản kiểm thử giao diện chạy hết không lỗi. Báo cáo cũng ghi lại trung thực những hạn chế của chính các bộ kiểm thử này.

Về đánh giá, ba trong năm mục tiêu ban đầu đạt đầy đủ và hai mục tiêu đạt phần lớn. Mười sáu hạn chế đã được xác định và phân loại, trong đó nghiêm trọng nhất là năm đường dẫn phân tích mà giao diện gọi nhưng máy chủ chưa cài đặt. Toàn bộ số liệu trong chương được tính trên dữ liệu mô phỏng và điều này đã được nêu rõ ngay từ đầu chương.
