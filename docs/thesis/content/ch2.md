# CHƯƠNG 2. CƠ SỞ LÝ THUYẾT VÀ CÔNG NGHỆ SỬ DỤNG

Chương này trình bày những kiến thức nền mà nhóm dựa vào để phân tích và xây dựng hệ thống DryFood: khái niệm chung về hệ thống thương mại điện tử và kiến trúc ứng dụng web, các công nghệ cụ thể đã dùng ở hai phía, cơ chế xác thực của hệ thống, các phương pháp phân tích dữ liệu và vai trò của mô hình ngôn ngữ lớn trong trợ lý ảo. Nguyên tắc xuyên suốt là chỉ trình bày những gì hệ thống thực sự sử dụng: mọi công nghệ được nêu đều có trong tệp khai báo phụ thuộc, mọi thuật toán được nêu đều có lớp mã nguồn tương ứng.

## 2.1. Hệ thống thương mại điện tử và kiến trúc ứng dụng web

### 2.1.1. Các thành phần cơ bản

Hệ thống thương mại điện tử là hệ thống thông tin hỗ trợ trao đổi hàng hóa qua mạng. Khác với trang giới thiệu sản phẩm, nó phải quản lý được trạng thái: tồn kho thay đổi theo thời gian, đơn hàng có vòng đời trạng thái, khách hàng có lịch sử giao dịch, mã giảm giá có số lượt sử dụng giới hạn. Phần khó của một hệ thống như vậy không nằm ở việc hiển thị danh sách sản phẩm mà nằm ở việc giữ tính nhất quán của dữ liệu khi nhiều thao tác cùng tác động lên một bản ghi.

Một hệ thống tối thiểu thường gồm danh mục sản phẩm, giỏ hàng, đơn hàng, khách hàng, khuyến mại, đánh giá và khu vực quản trị. Trong hệ thống DryFood, danh mục sản phẩm tương ứng với thực thể `Product` và bảng `products`; đơn hàng được lưu ở hai bảng `orders` và `order_items` kèm bảng `order_status_history` ghi lại từng lần chuyển trạng thái; khách hàng được tách thành hai thực thể `Customer` giữ hồ sơ mua hàng và `User` giữ thông tin đăng nhập. Giỏ hàng là ngoại lệ: hệ thống lưu giỏ hoàn toàn ở phía trình duyệt nên không có bảng dữ liệu tương ứng.

Ngoài các thành phần nghiệp vụ, hệ thống còn có thành phần phân tích dữ liệu, đặt ngay trong ứng dụng máy chủ thay vì tách thành dịch vụ riêng.

### 2.1.2. Kiến trúc ba lớp, ứng dụng một trang và phong cách REST

Hệ thống theo kiến trúc ba lớp: lớp trình bày chạy trong trình duyệt, lớp nghiệp vụ và lớp truy cập dữ liệu chạy trong cùng một tiến trình máy chủ. Cách chia này cho ranh giới trách nhiệm rõ ràng: lớp trình bày không biết gì về bảng dữ liệu, lớp truy cập dữ liệu không chứa quy tắc nghiệp vụ, lớp nghiệp vụ là nơi duy nhất quyết định một thao tác có hợp lệ hay không.

Lớp trình bày theo mô hình ứng dụng một trang: máy chủ chỉ gửi một tệp HTML rỗng kèm gói mã JavaScript, toàn bộ việc chuyển màn hình diễn ra trong trình duyệt. Ưu điểm là trải nghiệm liền mạch và giảm lưu lượng sau lần tải đầu; hạn chế là lần tải đầu nặng hơn và nội dung không được lập chỉ mục bởi máy tìm kiếm.

Máy chủ cung cấp giao diện lập trình ứng dụng theo phong cách REST: mỗi tài nguyên được định danh bằng một đường dẫn, hành động được biểu diễn bằng phương thức HTTP. Bốn phương thức được dùng là `GET` để đọc, `POST` để tạo, `PUT` để cập nhật và `DELETE` để xóa; kết quả trả về là JSON kèm mã trạng thái mô tả kết quả xử lý.

Bảng 2.1 tổng hợp các mã trạng thái thực sự xuất hiện trong mã nguồn và ngữ cảnh sử dụng.

[TABLE Bảng 2.1 - Các mã trạng thái HTTP được dùng trong hệ thống | 2.2c,6.3,7]
| Mã | Ý nghĩa | Ngữ cảnh xuất hiện trong hệ thống DryFood |
| --- | --- | --- |
| 200 | Thành công | Trả dữ liệu cho hầu hết yêu cầu đọc và cập nhật thành công |
| 201 | Đã tạo mới | Trả về sau khi đăng ký tài khoản, tạo sản phẩm, tạo đơn hàng, tạo đánh giá |
| 204 | Không có nội dung | Trả về sau khi đăng xuất, xóa sản phẩm, đổi mật khẩu thành công |
| 400 | Yêu cầu không hợp lệ | Vi phạm ràng buộc kiểm tra, số lượng không dương, sắp xếp không hỗ trợ, mã giảm giá trùng, trạng thái đơn không hợp lệ |
| 401 | Chưa xác thực hoặc không đủ quyền | Thiếu token, token hết hạn, hoặc tài khoản không phải quản trị viên gọi điểm cuối quản trị |
| 404 | Không tìm thấy | Không tồn tại bản ghi theo mã định danh, kể cả khi khách truy cập đơn của người khác |
| 409 | Xung đột dữ liệu | Vi phạm ràng buộc duy nhất, ví dụ trùng mã hàng hoặc xóa sản phẩm đã có trong đơn |
| 429 | Quá nhiều yêu cầu | Chạy lại phân tích khi chưa đủ năm phút kể từ lần trước |
| 500 | Lỗi máy chủ | Lỗi không lường trước, được bắt ở lớp xử lý ngoại lệ toàn cục |
[END]

Một chi tiết đáng lưu ý: hệ thống dùng mã 401 cho cả trường hợp chưa xác thực và không đủ quyền, thay vì dùng 403 cho trường hợp thứ hai. Đây là hành vi thực tế của bộ chặn yêu cầu: khi phát hiện người dùng không có quyền quản trị, bộ chặn ném ra ngoại lệ `UnauthorizedException` và lớp xử lý ngoại lệ toàn cục ánh xạ thành mã 401. Báo cáo ghi nhận đúng hành vi này thay vì mô tả theo thông lệ.

## 2.2. Công nghệ phía máy chủ

### 2.2.1. Java 21 và các tính năng được sử dụng

Hệ thống dùng Java 21, khai báo trong thuộc tính `java.version` của tệp `pom.xml`. Hai tính năng từ Java 16 trở đi được dùng nhiều là bản ghi (record) và biểu thức switch.

Bản ghi cho phép khai báo lớp bất biến chỉ để mang dữ liệu với cú pháp ngắn; trình biên dịch tự sinh hàm khởi tạo, hàm truy cập và các hàm `equals`, `hashCode`, `toString`. Mã nguồn dùng bản ghi cho các cấu trúc trung gian như `OrderRequest`, `PageProducts` và nhiều bản ghi trong lớp phân tích như `ForecastResult`, `ForecastPoint`, `ForecastOutput`. Nhờ tính bất biến, các cấu trúc này không bị sửa ngoài ý muốn sau khi tạo.

### 2.2.2. Spring Boot và các mô-đun sử dụng

Spring Boot là khung phát triển ứng dụng Java cho phép tạo ứng dụng web chạy độc lập với cấu hình tối thiểu, dựa trên nguyên lý tiêm phụ thuộc: các lớp không tự khởi tạo đối tượng mình cần mà khai báo nhu cầu trong hàm khởi tạo. Trong mã nguồn DryFood, mỗi lớp dịch vụ nhận các lớp truy cập dữ liệu qua hàm khởi tạo và không gọi `new` trên các lớp đó.

Dự án dùng Spring Boot 3.5.3, khai báo qua `spring-boot-starter-parent`. Các mô-đun trong `pom.xml` gồm `spring-boot-starter-web` cung cấp máy chủ nhúng và bộ định tuyến yêu cầu; `spring-boot-starter-data-jpa` cung cấp lớp tích hợp giữa đối tượng Java và cơ sở dữ liệu quan hệ; `spring-boot-starter-validation` cung cấp các chú thích kiểm tra dữ liệu đầu vào; `mysql-connector-j` là trình điều khiển kết nối MySQL; `spring-boot-devtools` hỗ trợ tự khởi động lại trong quá trình phát triển; và `spring-boot-starter-test` gồm các thư viện kiểm thử với JUnit 5.

Một điểm cần nêu vì nó ảnh hưởng tới cách đọc toàn bộ báo cáo: dự án **không** khai báo `spring-boot-starter-security` và **không** dùng thư viện JWT. Cơ chế xác thực và phân quyền do nhóm tự viết, trình bày ở mục 2.4.

### 2.2.3. Ánh xạ đối tượng quan hệ với JPA và Hibernate

JPA là đặc tả Java về ánh xạ đối tượng quan hệ, Hibernate là bản cài đặt được Spring Boot dùng mặc định. Mỗi lớp đánh dấu `@Entity` tương ứng một bảng, mỗi trường tương ứng một cột, các quan hệ được biểu diễn bằng `@ManyToOne` hoặc `@OneToMany`. Cấu hình `ddl-auto=update` cho phép Hibernate tự cập nhật cấu trúc bảng theo khai báo khi ứng dụng khởi động — thuận tiện trong giai đoạn phát triển nhưng không phù hợp cho môi trường sản xuất, nơi cấu trúc bảng cần được quản lý bằng kịch bản di trú có kiểm soát phiên bản.

Một vấn đề hiệu năng thường gặp với JPA là truy vấn N+1: khi duyệt danh sách đối tượng cha để lấy danh sách con, Hibernate có thể phát sinh một truy vấn riêng cho mỗi đối tượng cha. Mã nguồn DryFood xử lý ở ba chỗ: truy vấn đọc đơn hàng dùng `JOIN FETCH` để nạp sẵn danh sách mặt hàng trong cùng một lượt; điểm đánh giá trung bình của cả danh sách sản phẩm được tính bằng một truy vấn gộp nhóm duy nhất; và danh sách đơn hàng dùng phân trang hai bước, bước đầu lấy mã định danh của trang trên chính bảng đơn hàng rồi mới nạp chi tiết.

### 2.2.4. MySQL và mười một bảng dữ liệu

Hệ thống dùng MySQL làm hệ quản trị cơ sở dữ liệu quan hệ. Chuỗi kết nối trong `application.properties` trỏ tới cơ sở dữ liệu tên `dryfood` trên máy cục bộ, kèm tham số `createDatabaseIfNotExist=true` để tự tạo cơ sở dữ liệu ở lần chạy đầu và `sslMode=DISABLED` cho môi trường phát triển.

Cơ sở dữ liệu gồm mười một bảng. Nhóm nghiệp vụ gồm `products`, `customers`, `users`, `auth_tokens`, `orders`, `order_items`, `order_status_history`, `reviews` và `vouchers`; nhóm phục vụ phân tích gồm `analytics_jobs` và `analytics_snapshots`. Lược đồ chi tiết được trình bày ở mục 3.5.

MySQL được chọn vì dữ liệu của hệ thống có tính giao dịch: khi tạo một đơn hàng, nhiều bảng phải được cập nhật đồng thời và nếu một bước thất bại thì toàn bộ phải hoàn tác, yêu cầu mà bảng lưu trữ InnoDB đáp ứng được; ngoài ra các truy vấn phân tích dùng nhiều phép gộp nhóm và hàm ngày tháng mà MySQL hỗ trợ đầy đủ.

Một điểm cần nêu để tránh hiểu nhầm: tài liệu mô tả sản phẩm nói hệ thống dùng H2 trong bộ nhớ, nhưng mã nguồn cấu hình MySQL. Dấu vết còn lại của H2 chỉ là chú thích trong lớp `Voucher` giải thích lý do đặt tên cột `discount_value`, do `value` là từ khóa dành riêng trong H2 phiên bản 2.

### 2.2.5. Xử lý ngoại lệ và kiểm tra dữ liệu đầu vào

Hệ thống định nghĩa ba lớp ngoại lệ nghiệp vụ: `NotFoundException`, `BadRequestException` và `UnauthorizedException`. Ba lớp này được ánh xạ tới mã trạng thái HTTP tương ứng ở một lớp xử lý ngoại lệ toàn cục dùng chú thích `@RestControllerAdvice`, nhờ đó các lớp điều khiển và lớp dịch vụ có thể ném ngoại lệ mà không cần tự dựng thân phản hồi lỗi. Lớp này cũng bắt ngoại lệ vi phạm ràng buộc dữ liệu và trả về mã 409, đồng thời gộp các lỗi kiểm tra trường thành một thông điệp duy nhất.

Kiểm tra dữ liệu đầu vào diễn ra ở hai lớp: các chú thích kiểm tra trên trường của thực thể và bản ghi yêu cầu, ví dụ điểm đánh giá bị ràng buộc trong khoảng từ 1 tới 5; và các kiểm tra thủ công trong lớp dịch vụ cho những quy tắc phụ thuộc trạng thái cơ sở dữ liệu mà chú thích không diễn đạt được, ví dụ số lượng đặt hàng không vượt tồn kho hiện tại.

## 2.3. Công nghệ phía trình duyệt

### 2.3.1. React và mô hình thành phần

React là thư viện xây dựng giao diện dựa trên thành phần: mỗi thành phần là một hàm nhận dữ liệu đầu vào và trả về mô tả giao diện, và khi dữ liệu hoặc trạng thái thay đổi, React tính lại phần cần cập nhật. Hệ thống dùng React 18.3.1 với các móc `useState`, `useEffect`, `useMemo`, `useCallback`, ngữ cảnh để chia sẻ trạng thái đăng nhập và giỏ hàng, và cổng để hiển thị hộp thoại cùng ngăn kéo giỏ hàng ngoài cây DOM của trang.

Thư mục nguồn của giao diện chia thành các thư mục `api`, `auth`, `components`, `pages`, `store` và `utils`. Trong đó `pages` chứa các màn hình quản trị cùng hai màn hình đăng nhập và đăng ký, `store` chứa các màn hình của khu cửa hàng cùng hai ngữ cảnh, `components` chứa thành phần dùng lại được, và `api` chứa lớp gọi tới máy chủ.

### 2.3.2. Vite và cấu hình chuyển tiếp

Vite là công cụ dựng và máy chủ phát triển cho ứng dụng web hiện đại: trong chế độ phát triển, nó phục vụ mã nguồn dưới dạng mô-đun ES gốc và biên dịch từng tệp khi trình duyệt yêu cầu, nhờ đó thời gian khởi động không tăng theo kích thước dự án; khi đóng gói, Vite dùng Rollup để gộp và tối ưu.

Hệ thống dùng Vite 5.4.8 cùng `@vitejs/plugin-react` 4.3.1. Tệp cấu hình khai báo một quy tắc chuyển tiếp: mọi yêu cầu bắt đầu bằng `/api` được gửi tới máy chủ ứng dụng ở cổng 8080. Nhờ quy tắc này, mã phía trình duyệt chỉ cần gọi đường dẫn tương đối, không cần biết địa chỉ máy chủ, và tránh được vấn đề chính sách cùng nguồn gốc trong quá trình phát triển.

### 2.3.3. Tailwind CSS 4 và thư viện biểu đồ Recharts

Tailwind CSS là khung định kiểu theo hướng tiện ích: giao diện được mô tả bằng cách kết hợp các lớp tiện ích có sẵn ngay trong mã đánh dấu thay vì viết quy tắc CSS cho từng lớp có tên ngữ nghĩa. Hệ thống dùng Tailwind 4.0 với `@tailwindcss/vite`; phiên bản 4 khai báo cấu hình ngay trong tệp CSS thay vì trong một tệp JavaScript riêng. Tệp `index.css` khai báo các biến màu dùng chung, nhờ đó đổi bảng màu chỉ phải sửa một nơi.

Recharts là thư viện biểu đồ cho React, xây dựng trên nền SVG: mỗi biểu đồ được tạo bằng cách lồng các thành phần khai báo gồm khung, trục, lưới và dữ liệu, nhờ đó biểu đồ tự cập nhật khi dữ liệu thay đổi. Hệ thống dùng Recharts 3.10.1 cho biểu đồ đường doanh thu theo ngày, biểu đồ cột số đơn theo trạng thái và doanh thu theo danh mục, và biểu đồ thanh ngang cho sản phẩm bán chạy.

### 2.3.4. Bộ định tuyến phía máy khách và quản lý trạng thái

Bộ định tuyến phía máy khách ánh xạ đường dẫn trên thanh địa chỉ tới thành phần giao diện mà không yêu cầu máy chủ trả về trang mới. Hệ thống dùng `react-router-dom` 6.26.2, chia giao diện thành khu cửa hàng có tiền tố `/store` và khu quản trị có tiền tố `/admin`. Khu quản trị được bọc trong một thành phần yêu cầu vai trò `ADMIN`; nếu người dùng chưa đăng nhập hoặc không phải quản trị viên thì thành phần này chuyển hướng thay vì hiển thị nội dung. Đường dẫn gốc được xử lý bởi một thành phần chuyển hướng có điều kiện: quản trị viên vào khu quản trị, các trường hợp còn lại vào khu cửa hàng.

Hệ thống có hai loại trạng thái cần chia sẻ: trạng thái đăng nhập và trạng thái giỏ hàng. Cả hai được quản lý bằng ngữ cảnh React và lưu bền vào `localStorage`. Trạng thái đăng nhập lưu hai khóa `df_token` và `df_user`: khóa thứ nhất chứa token dùng để gọi các điểm cuối yêu cầu xác thực, khóa thứ hai chứa thông tin người dùng để giao diện hiển thị mà không phải gọi lại máy chủ sau mỗi lần tải trang. Trạng thái giỏ hàng lưu dưới khóa `df_cart` với nội dung là mảng các mặt hàng đã tuần tự hóa thành JSON, mỗi mặt hàng gồm mã sản phẩm, tên, đơn giá, đơn vị, đường dẫn ảnh, số lượng tồn tại thời điểm thêm và số lượng khách chọn.

Lưu giỏ hàng ở phía máy khách có ba hệ quả cần nêu: giỏ không đồng bộ giữa các thiết bị, không tồn tại nếu người dùng xóa dữ liệu trình duyệt, và số lượng tồn ghi trong giỏ có thể đã lạc hậu so với cơ sở dữ liệu. Hệ quả cuối được xử lý ở phía máy chủ: khi tạo đơn, lớp dịch vụ đọc lại số lượng tồn thực tế và từ chối đơn nếu không đủ hàng, thay vì tin vào con số mà trình duyệt gửi lên.

## 2.4. Xác thực và phân quyền trong hệ thống

### 2.4.1. Băm mật khẩu bằng PBKDF2

Mật khẩu không bao giờ được lưu dưới dạng văn bản thuần. Hệ thống dùng hàm dẫn xuất khóa PBKDF2 với thuật toán băm HMAC-SHA256, 120.000 vòng lặp, khóa dẫn xuất dài 256 bit và muối ngẫu nhiên 16 byte cho mỗi người dùng.

PBKDF2 có chủ đích làm chậm: nó băm mật khẩu kết hợp với muối và lặp lại nhiều lần. Với 120.000 vòng, việc kiểm tra một mật khẩu vẫn đủ nhanh để không ảnh hưởng trải nghiệm đăng nhập nhưng chi phí thử hàng loạt mật khẩu tăng lên nhiều bậc. Muối riêng cho từng người dùng bảo đảm hai người có cùng mật khẩu vẫn có giá trị băm khác nhau. Cần phân biệt hai vai trò: muối chống bảng tra trước, số vòng lặp chống thử vét cạn; cả hai đều không thay thế được yêu cầu về độ dài và độ phức tạp của mật khẩu, và không bảo vệ được trường hợp kẻ tấn công đã chiếm được phiên đang hoạt động.

### 2.4.2. Token mờ lưu cơ sở dữ liệu so với JWT

Hai hướng tiếp cận phổ biến để duy trì phiên đăng nhập là dùng JWT và dùng token mờ lưu trong cơ sở dữ liệu. JWT là chuỗi tự chứa các trường như mã người dùng và hạn dùng, được ký bằng khóa bí mật, nên máy chủ kiểm tra được tính hợp lệ mà không cần tra cứu cơ sở dữ liệu; đổi lại JWT đã phát hành không thể thu hồi trước hạn nếu không duy trì thêm danh sách đen. Token mờ là chuỗi ngẫu nhiên không mang thông tin bên trong, được lưu kèm mã người dùng và hạn dùng, nên mỗi yêu cầu phải tra cứu bảng token; đổi lại việc thu hồi có hiệu lực tức thời.

Hệ thống DryFood chọn hướng thứ hai. Token được tạo bằng 32 byte ngẫu nhiên, mã hóa Base64 theo biến thể an toàn cho URL, lưu vào bảng `auth_tokens` với thời gian sống bảy ngày. Yêu cầu gửi lên mang token trong tiêu đề `Authorization` theo dạng `Bearer <token>`. Bảng 2.2 so sánh hai hướng theo các tiêu chí liên quan tới hệ thống.

[TABLE Bảng 2.2 - So sánh JWT và token mờ lưu cơ sở dữ liệu | 3.4,5.6,6.5]
| Tiêu chí | JWT | Token mờ lưu cơ sở dữ liệu (hệ thống đang dùng) |
| --- | --- | --- |
| Nội dung token | Tự chứa thông tin người dùng và hạn dùng | Chuỗi ngẫu nhiên, không mang thông tin |
| Kiểm tra mỗi yêu cầu | Kiểm tra chữ ký, không cần tra cứu | Tra cứu bảng `auth_tokens` theo token |
| Thu hồi trước hạn | Khó, cần thêm danh sách đen | Xóa dòng là mất hiệu lực ngay |
| Phụ thuộc thư viện | Cần thư viện JWT | Không cần thư viện ngoài |
| Kích thước tiêu đề | Lớn hơn | Nhỏ, cố định 32 byte trước khi mã hóa |
| Phù hợp với hệ thống | Hệ thống nhiều dịch vụ độc lập | Ứng dụng đơn khối như DryFood |
[END]

Trong hệ thống, cơ chế thu hồi tức thời được dùng ở hai chỗ có ý nghĩa bảo mật: khi người dùng đăng xuất, dòng token tương ứng bị xóa; và một tác vụ dọn dẹp xóa các token đã hết hạn để bảng không phình ra theo thời gian. Một điểm cần nêu trung thực: thao tác đổi mật khẩu hiện chỉ cập nhật giá trị băm mà không xóa token, nên phiên hiện tại vẫn còn hiệu lực. Điểm này được ghi vào danh sách hạn chế ở chương 4.

### 2.4.3. Bộ chặn yêu cầu và quy tắc phân quyền

Phân quyền được thực hiện ở một bộ chặn yêu cầu HTTP chạy trước khi yêu cầu vào tới lớp điều khiển. Bộ chặn đọc tiêu đề `Authorization`, tra token trong bảng, kiểm tra hạn dùng, rồi gắn thông tin người dùng vào yêu cầu; nếu một bước thất bại, bộ chặn ném ngoại lệ và yêu cầu dừng lại.

Quy tắc phân quyền chia thành ba nhóm: đường dẫn công khai không cần token gồm đăng ký, đăng nhập, đọc sản phẩm, đọc đánh giá và điểm cuối trợ lý ảo; đường dẫn yêu cầu đăng nhập nhưng không yêu cầu vai trò cụ thể gồm thông tin cá nhân, đơn hàng của chính mình và đánh giá; đường dẫn chỉ dành cho quản trị viên gồm toàn bộ đường dẫn quản lý khách hàng, bảng điều khiển, xuất dữ liệu, các thao tác ghi trên sản phẩm và các thao tác cập nhật hoặc xóa đơn hàng.

Một điểm hay bị hiểu sai: cùng một đường dẫn có thể vừa thuộc nhóm công khai vừa thuộc nhóm quản trị tùy theo phương thức HTTP. Ví dụ, đọc danh sách sản phẩm là công khai, nhưng tạo sản phẩm mới trên cùng đường dẫn lại yêu cầu vai trò quản trị. Bộ chặn xử lý điều này bằng cách so khớp cả phương thức lẫn đường dẫn.

Ngoài lớp phân quyền tập trung, một số lớp điều khiển còn kiểm tra ở mức chi tiết hơn. Lớp điều khiển đơn hàng, khi nhận yêu cầu từ tài khoản khách hàng, ép mã khách hàng trong yêu cầu về đúng mã gắn với tài khoản đó, nhờ vậy dù phía trình duyệt bị sửa để gửi mã khách hàng khác thì đơn vẫn được tạo cho đúng người đang đăng nhập. Lớp điều khiển mã giảm giá kiểm tra riêng vai trò quản trị trước khi cho phép tạo, sửa hoặc xóa, vì danh sách mã giảm giá được phép đọc công khai.

## 2.5. Mô hình hóa hệ thống bằng UML

### 2.5.1. Bốn loại sơ đồ được sử dụng

UML là ngôn ngữ mô hình hóa thống nhất dùng để đặc tả, trực quan hóa và tài liệu hóa hệ thống phần mềm, có vai trò kép trong một khóa luận: công cụ tư duy giúp phát hiện chỗ thiếu rõ ràng trước khi viết mã, và phương tiện truyền đạt giúp người đọc nắm cấu trúc hệ thống mà không phải đọc toàn bộ mã nguồn. Nhóm dùng bốn loại sơ đồ: use case mô tả hệ thống làm gì từ góc nhìn người sử dụng; tuần tự mô tả một kịch bản theo thời gian; lớp mô tả cấu trúc tĩnh của mã nguồn; và thực thể liên kết mô tả cấu trúc dữ liệu ở mức bảng và khóa ngoại.

### 2.5.2. Sơ đồ use case và ý nghĩa của hai quan hệ

Sơ đồ use case gồm tác nhân, ca sử dụng và quan hệ giữa chúng. Tác nhân là người hoặc hệ thống bên ngoài tương tác với hệ thống; ca sử dụng là một chức năng trọn vẹn mà tác nhân nhận được giá trị. Quan hệ `«include»` biểu diễn việc một ca sử dụng luôn bao gồm hành vi của ca sử dụng khác như một bước bắt buộc; quan hệ `«extend»` biểu diễn hành vi tùy chọn chỉ xảy ra trong một số điều kiện. Phân biệt đúng hai quan hệ này quan trọng vì nó phản ánh đúng luồng điều khiển trong mã nguồn.

Sáu sơ đồ use case trong báo cáo được vẽ bằng một kịch bản Python tự viết dùng thư viện matplotlib, với nhãn tiếng Việt và độ phân giải 300 điểm ảnh trên inch. Lý do không dùng bố cục tự động của công cụ vẽ thông thường là bố cục đó tạo ra hình quá cao hoặc các đường nối cắt qua hình elip, không đạt yêu cầu trình bày của một báo cáo in.

### 2.5.3. Sơ đồ tuần tự và giá trị kiểm chứng

Sơ đồ tuần tự biểu diễn tương tác theo trục thời gian dọc: mỗi thành phần tham gia có một đường sống, các mũi tên ngang là lời gọi hoặc trả về, các khung bao quanh một nhóm mũi tên biểu diễn điều kiện rẽ nhánh hoặc vòng lặp. Đây là loại sơ đồ có giá trị kiểm chứng cao nhất trong báo cáo vì nó buộc phải trả lời những câu hỏi cụ thể: ai gọi ai, theo thứ tự nào, điều kiện rẽ nhánh là gì, mã lỗi trả về là gì. Nhóm đã dùng chính các sơ đồ này để rà lại mã nguồn; ví dụ bản nháp mô tả hủy đơn hàng không hoàn lại tồn kho, nhưng khi đọc lại lớp dịch vụ đơn hàng thì thấy có hàm hoàn kho được gọi trong nhánh hủy, nên sơ đồ đã được sửa.

### 2.5.4. Sơ đồ lớp, sơ đồ thực thể liên kết và công cụ vẽ

Sơ đồ lớp mô tả các lớp cùng thuộc tính, phương thức và quan hệ. Báo cáo có hai sơ đồ lớp với hai mục đích khác nhau: một sơ đồ mô tả các thực thể nghiệp vụ, một sơ đồ mô tả cách mã nguồn được phân tầng theo kiến trúc MVC.

Sơ đồ thực thể liên kết mô tả dữ liệu ở mức vật lý: mỗi hình chữ nhật là một bảng, mỗi dòng là một cột kèm kiểu dữ liệu, các đường nối là khóa ngoại kèm bội số. Sơ đồ này được xây dựng bằng cách truy vấn trực tiếp từ điển dữ liệu của cơ sở dữ liệu đang chạy, không dựa vào chú thích trong mã nguồn, nhờ đó phản ánh đúng cấu trúc thật kể cả những khác biệt giữa khai báo và cấu trúc trên đĩa.

Các sơ đồ tuần tự, lớp và thực thể liên kết được vẽ bằng PlantUML, công cụ mô tả sơ đồ bằng văn bản, nhờ đó sơ đồ nằm trong hệ thống quản lý phiên bản và tái tạo được bất cứ lúc nào. Nhóm dùng chế độ bố cục `smetana` cho sơ đồ lớp và sơ đồ thực thể liên kết để có bố cục gọn hơn.

## 2.6. Phân tích dữ liệu khách hàng và dữ liệu bán hàng

Toàn bộ các phương pháp dưới đây được viết bằng Java dưới dạng thuật toán thống kê thuần túy. Hệ thống không huấn luyện mô hình học máy, không dùng thư viện học sâu và không có thành phần Python. Gọi tên chính xác phương pháp là yêu cầu về tính trung thực học thuật, không chỉ là vấn đề thuật ngữ.

### 2.6.1. Mô hình RFM

Mô hình RFM phân nhóm khách hàng theo ba chiều trích từ lịch sử giao dịch: mức độ gần đây (Recency), tần suất (Frequency) và giá trị tiền tệ (Monetary), xuất phát từ quan sát rằng khách vừa mua gần đây, mua nhiều lần và chi nhiều tiền có xác suất mua lại cao hơn. Recency là số ngày kể từ lần mua gần nhất, càng nhỏ càng tốt; Frequency là số đơn đã hoàn thành trong kỳ; Monetary là tổng giá trị tiền của các đơn đó.

Có hai cách dùng ba chỉ số này: chia mỗi chiều thành các khoảng theo phân vị của toàn bộ tập khách hàng rồi ghép thành mã ba ký tự, hoặc đặt ngưỡng tuyệt đối cho từng chiều và phân nhóm bằng chuỗi điều kiện có thứ tự ưu tiên. Hệ thống DryFood dùng cách thứ hai, có ưu điểm là kết quả dễ giải thích và không phụ thuộc phân bố dữ liệu hiện tại, nhưng ngưỡng phải chọn theo đặc thù kinh doanh và cần rà soát khi quy mô thay đổi. Bộ ngưỡng cụ thể được trình bày ở chương 3.

### 2.6.2. Điểm nguy cơ rời bỏ

Bên cạnh phân nhóm, hệ thống tính một điểm số liên tục thể hiện mức nguy cơ rời bỏ, bằng cách chuẩn hóa ba chỉ số RFM về khoảng từ 0 tới 1 theo hướng càng cao càng nguy hiểm rồi lấy tổ hợp tuyến tính có trọng số: recency chia cho 90 ngày và chặn trên ở 1; frequency được đảo bằng 1 trừ tỉ lệ giữa số đơn và 5; monetary được đảo tương tự với mốc 100.000 đồng. Trọng số ba thành phần là 0,5; 0,3 và 0,2, phản ánh việc thời điểm mua gần nhất là dấu hiệu mạnh nhất về khả năng quay lại. Điểm cuối cùng nhân 100 để đưa về thang 0 tới 100. Các mốc 90 ngày, 5 đơn và 100.000 đồng là lựa chọn thiết kế, không phải kết quả hiệu chỉnh trên dữ liệu thật.

### 2.6.3. Dự báo nhu cầu và gợi ý sản phẩm

Với từng sản phẩm, hệ thống tính số lượng bán ra trong một cửa sổ thời gian gần nhất, chia cho số ngày của cửa sổ để được tốc độ bán trung bình mỗi ngày, rồi nhân với số ngày của kỳ dự báo. So sánh nhu cầu dự kiến với tồn kho hiện tại cho ra một trong ba trạng thái: chưa có dữ liệu bán, cần nhập thêm, hoặc tồn kho đủ.

Phương pháp này có hai giả định cần nêu rõ. Giả định thứ nhất là tốc độ bán kỳ tới bằng tốc độ bán trung bình kỳ trước, tức bỏ qua xu hướng và mùa vụ. Giả định thứ hai là nhu cầu không bị giới hạn bởi tồn kho. Giả định thứ hai đặc biệt dễ bị vi phạm: nếu một sản phẩm hết hàng giữa kỳ, số lượng bán ghi nhận sẽ thấp hơn nhu cầu thật và hệ thống sẽ dự báo thiếu.

Với gợi ý sản phẩm, hệ thống cài đặt một dạng đơn giản của phương pháp gợi ý dựa trên luật kết hợp. Với một sản phẩm đang được xem, hệ thống đếm số đơn hàng chứa đồng thời sản phẩm đó và một sản phẩm khác, rồi chia cho số đơn chứa sản phẩm đang xem để được tỉ lệ đồng xuất hiện; tỉ lệ này đóng vai trò điểm số, các sản phẩm được sắp xếp giảm dần và lấy một số lượng giới hạn. Nếu chưa đủ số lượng, hệ thống bổ sung bằng các sản phẩm bán chạy nhất.

So với các phương pháp dựa trên ma trận phân rã hay học biểu diễn, cách làm này tính được trực tiếp bằng vài câu truy vấn gộp nhóm, không cần bước huấn luyện, và kết quả giải thích được bằng một câu: sản phẩm này thường được mua cùng sản phẩm kia. Hạn chế là nó chỉ hoạt động khi đã có đủ dữ liệu đồng mua; với sản phẩm mới chưa có đơn hàng, hệ thống không có tín hiệu nào ngoài danh sách bán chạy.

Logic gợi ý này có trong lớp dịch vụ phân tích nhưng chưa được mở thành điểm cuối API hoàn chỉnh. Giao diện chi tiết sản phẩm có gọi một điểm cuối gợi ý, nhưng điểm cuối đó không tồn tại ở máy chủ nên trả về lỗi; chi tiết được trình bày ở chương 4.

## 2.7. Dự báo chuỗi thời gian bằng phương pháp thống kê

### 2.7.1. Bài toán và ba chỉ số đánh giá

Dự báo chuỗi thời gian là bài toán ước lượng giá trị tương lai của một chuỗi số liệu quan sát theo thời gian; trong hệ thống, chuỗi được dự báo là doanh thu theo ngày.

Để đánh giá một phương pháp mà không chờ tới tương lai, người ta dùng kỹ thuật kiểm chứng lùi: chia chuỗi thành phần huấn luyện và phần kiểm tra, dự báo các điểm trong phần kiểm tra bằng mô hình chỉ nhìn thấy phần huấn luyện, rồi so sánh với giá trị thật. Ba chỉ số sai số thường dùng là MAE, RMSE và MAPE. MAE là trung bình trị tuyệt đối sai số, cùng đơn vị với dữ liệu nên dễ diễn giải. RMSE là căn bậc hai của trung bình bình phương sai số, phạt nặng các sai số lớn. MAPE là trung bình tỉ lệ phần trăm sai số, dễ so sánh giữa các chuỗi khác đơn vị nhưng không xác định khi giá trị thật bằng 0 và thiên lệch khi giá trị thật rất nhỏ. Hệ thống dùng cả ba vì mỗi chỉ số bộc lộ một khía cạnh khác nhau của sai số.

### 2.7.2. Bốn phương pháp được cài đặt

Trung bình trượt dự báo giá trị kỳ tới bằng trung bình của k giá trị gần nhất. Với k bằng 7, phương pháp này làm phẳng biến động ngắn và phù hợp với chuỗi có chu kỳ tuần vì mỗi giá trị dự báo là trung bình của đúng một tuần. Ưu điểm là đơn giản và bền với nhiễu; hạn chế là luôn trễ so với xu hướng.

Naive theo mùa dự báo giá trị kỳ tới bằng đúng giá trị của cùng kỳ trong chu kỳ trước, tức lấy giá trị của bảy ngày trước nếu chu kỳ là một tuần. Phương pháp này giữ được hình dạng chu kỳ nhưng rất nhạy với nhiễu: một ngày bất thường sẽ được lặp lại đúng một tuần sau. Vì vậy nó thường được dùng làm mốc so sánh — một mô hình phức tạp chỉ có giá trị nếu dự báo tốt hơn mốc này.

San mũ Holt-Winters mở rộng trung bình trượt bằng cách gán trọng số giảm dần cho các quan sát cũ, đồng thời tách chuỗi thành ba thành phần là mức, xu hướng và mùa vụ; mỗi thành phần được cập nhật đệ quy với một hệ số làm mịn riêng. Hệ số càng gần 1 thì mô hình càng bám sát dữ liệu mới nhất nhưng càng dễ bị nhiễu; càng gần 0 thì càng ổn định nhưng càng chậm thích nghi. Hệ thống dùng biến thể cộng tính với chu kỳ bảy ngày, phù hợp khi biên độ mùa vụ không tăng theo mức của chuỗi. Điều kiện áp dụng là chuỗi phải có ít nhất hai chu kỳ đầy đủ, tức khoảng mười bốn điểm dữ liệu.

Hồi quy tuyến tính xem giá trị của chuỗi là hàm bậc nhất của chỉ số thời gian và ước lượng hai hệ số chặn và độ dốc bằng phương pháp bình phương nhỏ nhất. Phương pháp này nắm được xu hướng dài hạn nhưng không nắm được chu kỳ, nên với chuỗi doanh thu có dao động tuần thường kém chính xác hơn Holt-Winters.

### 2.7.3. Cơ chế chọn phương pháp, khoảng tin cậy và mốc đối chứng

Hệ thống không cố định một phương pháp cho mọi chuỗi. Với mỗi lần dự báo, nó chạy kiểm chứng lùi cho cả bốn phương pháp và chọn phương pháp có MAPE thấp nhất trên phần kiểm tra. Cách này thích nghi được với chuỗi có đặc điểm khác nhau, đổi lại chi phí tính toán tăng và kết quả có thể đổi phương pháp giữa các lần chạy nếu các phương pháp có sai số sát nhau.

Khoảng tin cậy của mỗi điểm dự báo được tính bằng cách lấy giá trị dự báo cộng trừ 1,96 lần RMSE của phương pháp được chọn. Đây là xấp xỉ dựa trên giả định sai số phân bố gần chuẩn và không đổi phương sai theo thời gian. Với chuỗi doanh thu bán lẻ có nhiều ngày bất thường, giả định này chỉ đúng ở mức xấp xỉ, nên khoảng tin cậy cần được hiểu là chỉ báo độ bất định tương đối chứ không phải khoảng có ý nghĩa xác suất chặt chẽ.

Một đặc điểm thiết kế đáng nêu: phần dự báo tồn tại dưới hai dạng song song. Dạng thứ nhất là một hàm dự báo đơn giản tính trung bình doanh thu theo thứ trong tuần trên cửa sổ sáu mươi ngày, dùng cho bảng điều khiển. Dạng thứ hai là công cụ dự báo chuỗi thời gian đầy đủ với bốn phương pháp và kiểm chứng lùi. Công cụ thứ hai đóng vai trò mốc đối chứng độc lập cho phần dự báo do mô hình ngôn ngữ lớn sinh ra: thay vì tin vào con số mô hình trả về, hệ thống so sánh với kết quả tính bằng Java và từ chối những dự báo lệch quá một ngưỡng cho trước.

## 2.8. Mô hình ngôn ngữ lớn trong trợ lý ảo

### 2.8.1. Giao diện Chat Completions và cách gọi

Mô hình ngôn ngữ lớn là mô hình học sâu được huấn luyện trên khối lượng văn bản lớn, có khả năng sinh văn bản phản hồi theo ngữ cảnh. Hệ thống không huấn luyện mô hình mà gọi qua giao diện lập trình ứng dụng của nhà cung cấp.

Giao diện được dùng là Chat Completions của OpenAI. Một yêu cầu gồm danh sách thông điệp, mỗi thông điệp có vai trò (chỉ dẫn hệ thống, câu hỏi của người dùng, hoặc câu trả lời trước đó) và nội dung. Máy chủ gửi yêu cầu dạng JSON kèm khóa truy cập trong tiêu đề và nhận về văn bản phản hồi.

Hệ thống dùng lớp `java.net.http.HttpClient` có sẵn trong Java, đặt thời gian chờ kết nối mười giây và cho phép theo chuyển hướng. Yêu cầu được gửi kèm tham số yêu cầu định dạng đầu ra là một đối tượng JSON; nếu dịch vụ trả về mã lỗi 400 vì tham số này, hệ thống thử lại một lần mà không kèm tham số đó. Mọi lỗi khác dẫn tới việc trả về giá trị rỗng để tầng gọi phía trên chuyển sang phương án dự phòng.

Khóa truy cập được đọc từ biến môi trường có tên `OPENAI_API_KEY`. Khóa không nằm trong kho mã và không xuất hiện trong bất kỳ tệp nào của báo cáo. Nếu biến môi trường không tồn tại, cờ bật của lớp này bằng sai và toàn bộ hệ thống chạy bình thường bằng tầng luật, không có lời gọi mạng nào ra bên ngoài.

### 2.8.2. Ràng buộc chống bịa số liệu

Vấn đề cố hữu của mô hình ngôn ngữ lớn là hiện tượng tạo ra nội dung nghe hợp lý nhưng không đúng thực tế, bao gồm việc tạo ra các con số không có trong dữ liệu. Với một hệ thống thương mại, một con số doanh thu sai không chỉ là lỗi trình bày mà có thể dẫn tới quyết định kinh doanh sai.

Hệ thống xử lý vấn đề này bằng kiến trúc hai tầng áp dụng cho cả trợ lý ảo lẫn pipeline phân tích. Nguyên tắc là: tầng luật tính toán trước và luôn có kết quả; tầng mô hình ngôn ngữ chỉ được diễn đạt lại nội dung đã có, không được thêm số liệu mới.

Với trợ lý ảo, tầng luật thực hiện bốn bước theo thứ tự ưu tiên: tra cứu đơn hàng theo mã nếu câu hỏi chứa một dãy số đủ dài, trả lời câu hỏi thường gặp theo bảy nhóm chủ đề, tìm sản phẩm theo từ khóa, và cuối cùng là câu trả lời mặc định. Câu hỏi được chuẩn hóa bằng cách chuyển về chữ thường và bỏ toàn bộ dấu tiếng Việt trước khi so khớp, nhờ đó câu hỏi có dấu và không dấu cho cùng kết quả.

Với pipeline phân tích, tầng luật tính các chỉ số từ cơ sở dữ liệu và cả kết quả dự báo bằng Java, rồi đưa tất cả vào chỉ dẫn gửi cho mô hình. Mô hình được yêu cầu chỉ mô tả lại và bình luận trên các con số đó. Bảng 2.3 tóm tắt sự phân chia trách nhiệm giữa hai tầng.

[TABLE Bảng 2.3 - Phân chia trách nhiệm giữa tầng luật và tầng mô hình ngôn ngữ | 4.2,5.1,6.2]
| Khía cạnh | Tầng luật | Tầng mô hình ngôn ngữ lớn |
| --- | --- | --- |
| Nguồn số liệu | Truy vấn trực tiếp cơ sở dữ liệu | Không được tạo số liệu mới |
| Vai trò | Tính toán và quyết định nội dung | Diễn đạt lại cho tự nhiên, gợi ý cách trình bày |
| Hoạt động khi thiếu khóa truy cập | Luôn hoạt động | Không được gọi |
| Hoạt động khi dịch vụ lỗi | Luôn hoạt động | Chuyển sang nguyên văn của tầng luật |
| Thời gian phản hồi | Vài mili giây tới vài trăm mili giây | Vài giây, có thể vượt thời gian chờ |
| Kết quả khi kiểm tra chéo thất bại | Không áp dụng | Bị loại, dùng kết quả của tầng luật |
[END]

### 2.8.3. Kiểm tra chéo và cơ chế dự phòng

Với pipeline phân tích, sau khi mô hình trả về một đối tượng JSON, hệ thống không lưu ngay mà chạy một bộ kiểm tra độc lập. Bộ kiểm tra xác nhận sự hiện diện của tám trường bắt buộc, kiểm tra từng điểm dự báo không âm và không phải giá trị không hợp lệ, và thỏa mãn điều kiện cận dưới nhỏ hơn hoặc bằng giá trị dự báo nhỏ hơn hoặc bằng cận trên. Quan trọng nhất, bộ kiểm tra so sánh dự báo của mô hình với dự báo tính bằng Java và với các con số thống kê từ cơ sở dữ liệu; nếu lệch quá năm mươi phần trăm hoặc nếu tổng số khách hàng không khớp cơ sở dữ liệu thì toàn bộ kết quả bị coi là không hợp lệ.

Khi kết quả không hợp lệ, hệ thống thử lại một lần. Nếu vẫn không hợp lệ, hoặc nếu mô hình không phản hồi, trả về JSON không phân tích được, hoặc không có khóa truy cập, hệ thống ghi lý do vào trường lỗi của bản ghi công việc và dùng hoàn toàn kết quả tính bằng Java. Trường nguồn của ảnh chụp kết quả phân biệt hai trường hợp bằng hai giá trị `ai` và `fallback`, nhờ đó người vận hành luôn biết kết quả đang xem được tạo ra theo đường nào.

Cách thiết kế này đặt mô hình ngôn ngữ vào vị trí một thành phần tùy chọn có thể mất mà không làm hỏng hệ thống, đồng thời biến việc kiểm tra số liệu thành một bước bắt buộc trong luồng xử lý thay vì một lời nhắc trong chỉ dẫn.

## 2.9. Đóng gói, triển khai và tổng hợp công nghệ

### 2.9.1. Đóng gói bằng Docker và cấu hình triển khai

Docker là nền tảng đóng gói ứng dụng cùng môi trường chạy vào một đơn vị gọi là ảnh, từ đó tạo ra các phiên chạy độc lập; lợi ích chính là loại bỏ khác biệt môi trường giữa máy phát triển và máy chủ. Kho mã có một tệp `Dockerfile` cho phần máy chủ, xây dựng ảnh theo nhiều bước: bước đầu dùng ảnh có sẵn Maven để biên dịch và đóng gói, bước sau chỉ chép tệp jar đã tạo vào một ảnh Java gọn hơn. Cách làm nhiều bước giúp ảnh cuối không chứa mã nguồn và công cụ biên dịch, giảm kích thước và giảm bề mặt tấn công.

Kho mã cũng có tệp cấu hình triển khai cho dịch vụ máy chủ và cơ sở dữ liệu cùng tài liệu hướng dẫn triển khai. Các tệp này được giữ lại như một phần của dự án nhưng không được dùng trong quá trình thực hiện khóa luận: toàn bộ việc chạy thử, kiểm thử và chụp ảnh minh chứng đều thực hiện trên môi trường cục bộ. Không dùng bản triển khai là yêu cầu bắt buộc nhằm bảo đảm không tác động tới dữ liệu thật và không phụ thuộc dịch vụ bên ngoài khi đánh giá kết quả.

### 2.9.2. Môi trường chạy cục bộ dùng trong khóa luận

Môi trường thực tế dùng để chạy thử gồm bốn thành phần: máy chủ ứng dụng trên cổng 8080, máy chủ phát triển giao diện trên cổng 5173 chuyển tiếp các yêu cầu `/api` sang cổng 8080, cơ sở dữ liệu MySQL trên cổng 3306, và một trình duyệt điều khiển tự động để chụp ảnh giao diện. Chi tiết cấu hình, phiên bản công cụ và kết quả chạy được trình bày ở mục 4.1.

### 2.9.3. Tổng hợp công nghệ và phiên bản

Bảng 2.4 tổng hợp toàn bộ công nghệ đã nêu trong chương này cùng phiên bản cụ thể đọc từ tệp khai báo phụ thuộc của dự án.

[TABLE Bảng 2.4 - Tổng hợp công nghệ và phiên bản dùng trong hệ thống | 3.6,4.2,4.0,3.7]
| Thành phần | Công nghệ | Phiên bản | Vai trò trong hệ thống |
| --- | --- | --- | --- |
| Ngôn ngữ máy chủ | Java | 21 | Ngôn ngữ cài đặt toàn bộ phần máy chủ |
| Khung máy chủ | Spring Boot | 3.5.3 | Máy chủ HTTP, tiêm phụ thuộc, cấu hình |
| Truy cập dữ liệu | Spring Data JPA / Hibernate | Theo Spring Boot 3.5.3 | Ánh xạ thực thể và truy vấn cơ sở dữ liệu |
| Kiểm tra dữ liệu | Spring Boot Starter Validation | Theo Spring Boot 3.5.3 | Kiểm tra ràng buộc đầu vào |
| Cơ sở dữ liệu | MySQL | Bản cài trên máy | Lưu trữ dữ liệu quan hệ |
| Trình điều khiển | mysql-connector-j | Theo Spring Boot 3.5.3 | Kết nối Java tới MySQL |
| Quản lý phụ thuộc | Apache Maven | 3.9.9 | Biên dịch, đóng gói, chạy kiểm thử |
| Thư viện giao diện | React | 18.3.1 | Xây dựng giao diện theo thành phần |
| Định tuyến | react-router-dom | 6.26.2 | Định tuyến phía máy khách |
| Biểu đồ | Recharts | 3.10.1 | Biểu đồ doanh thu, trạng thái, danh mục |
| Biểu tượng | @phosphor-icons/react | 2.1.10 | Bộ biểu tượng giao diện |
| Phông chữ | @fontsource/be-vietnam-pro | 5.3.0 | Phông chữ tự lưu trữ cho giao diện |
| Công cụ dựng | Vite | 5.4.8 | Máy chủ phát triển và đóng gói giao diện |
| Bộ nạp React | @vitejs/plugin-react | 4.3.1 | Biên dịch JSX |
| Định kiểu | Tailwind CSS | 4.0 | Định kiểu theo tiện ích |
| Vẽ sơ đồ | PlantUML | Bản dựng cục bộ | Sơ đồ tuần tự, lớp, thực thể liên kết |
| Vẽ use case | matplotlib | 3.x | Sơ đồ use case tùy biến bố cục |
| Đóng gói | Docker | Không ghim phiên bản | Đóng gói ứng dụng máy chủ |
[END]

## 2.10. Tổng kết chương

Chương này đã trình bày nền tảng lý thuyết và công nghệ của hệ thống DryFood theo ba nhóm nội dung.

Nhóm thứ nhất là các khái niệm về hệ thống thương mại điện tử và kiến trúc ứng dụng: các thành phần nghiệp vụ cơ bản, kiến trúc ba lớp, mô hình ứng dụng một trang, phong cách REST và ý nghĩa của từng mã trạng thái HTTP được dùng trong hệ thống.

Nhóm thứ hai là công nghệ cụ thể ở hai phía. Phía máy chủ gồm Java 21, Spring Boot 3.5.3 với sáu mô-đun, JPA và Hibernate cùng ba kỹ thuật xử lý vấn đề hiệu năng đã áp dụng trong mã nguồn, MySQL với mười một bảng, và cách tổ chức xử lý ngoại lệ. Phía trình duyệt gồm React 18, Vite 5, Tailwind CSS 4, Recharts, bộ định tuyến phía máy khách và cách quản lý hai loại trạng thái toàn cục. Chương cũng trình bày cơ chế xác thực tự viết của hệ thống, gồm băm mật khẩu PBKDF2 với 120.000 vòng lặp, token mờ 32 byte lưu trong cơ sở dữ liệu thay vì JWT, và bộ chặn yêu cầu phân quyền theo ba nhóm đường dẫn.

Nhóm thứ ba là các phương pháp phân tích dữ liệu: mô hình RFM với cách phân nhóm bằng ngưỡng tuyệt đối, công thức tính điểm nguy cơ rời bỏ, dự báo nhu cầu theo sản phẩm với hai giả định cần nêu rõ, gợi ý sản phẩm dựa trên đồng mua, bốn phương pháp dự báo chuỗi thời gian cùng ba chỉ số sai số và kỹ thuật kiểm chứng lùi, và kiến trúc hai tầng của trợ lý ảo với cơ chế kiểm tra chéo chống bịa số liệu.

Một điểm xuyên suốt cần nhấn lại: mọi công nghệ và phương pháp nêu trong chương đều tương ứng với mã nguồn thật của dự án. Chương không mô tả Spring Security, không mô tả JWT, không mô tả cơ sở dữ liệu H2, không mô tả mô hình học sâu và không mô tả thành phần Python, vì những thứ đó không có trong hệ thống. Những nội dung này đôi khi xuất hiện trong tài liệu mô tả sản phẩm của dự án, và việc đối chiếu lại với mã nguồn là cần thiết để báo cáo không lặp lại sai sót đó.

Trên nền tảng đã trình bày, chương 3 đi vào phân tích yêu cầu và thiết kế hệ thống, bắt đầu từ khảo sát yêu cầu chức năng và phi chức năng, tiếp đó là xác định tác nhân và vẽ sáu sơ đồ use case, mười lăm kịch bản tuần tự, thiết kế dữ liệu và thiết kế lớp.
