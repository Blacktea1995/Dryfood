# CHƯƠNG 1. TỔNG QUAN VỀ ĐỀ TÀI

## 1.1. Lý do chọn đề tài

Thương mại điện tử tại Việt Nam trong những năm gần đây đã chuyển từ giai đoạn mở rộng số lượng người dùng sang giai đoạn cạnh tranh bằng chất lượng vận hành. Khi chi phí thu hút một khách hàng mới ngày càng cao, phần lớn lợi nhuận của một cửa hàng trực tuyến không còn đến từ việc có thêm người truy cập, mà đến từ việc giữ được khách hàng đã mua quay lại và từ việc ra quyết định nhập hàng đúng thời điểm. Hai yêu cầu đó đòi hỏi một hệ thống không chỉ bán được hàng, mà còn ghi nhận được hành vi mua và biến dữ liệu đó thành thông tin có thể hành động được.

Nhóm thực hiện nhận thấy các hệ thống bán hàng quy mô nhỏ thường dừng ở ba chức năng: xem sản phẩm, thêm vào giỏ và đặt hàng. Trang quản trị nếu có thì cũng chỉ dừng ở việc xem danh sách và sửa thông tin. Việc phân nhóm khách hàng, cảnh báo khách có nguy cơ rời bỏ và dự báo nhu cầu hầu như không được thực hiện, hoặc được thực hiện bằng bảng tính thủ công và không cập nhật thường xuyên. Khoảng trống này là động lực để nhóm chọn đề tài xây dựng một hệ thống thương mại điện tử có kèm năng lực phân tích dữ liệu bán hàng ngay bên trong, thay vì bổ sung như một công cụ tách rời.

Đồ khô là một ngành hàng phù hợp để thử nghiệm hướng tiếp cận này. Danh mục mặt hàng của một cửa hàng đồ khô thường rộng, có nhiều đơn vị bán khác nhau theo khối lượng, và biên độ tiêu thụ theo mùa rõ rệt; đồng thời đặc điểm bảo quản dài khiến bài toán tồn kho trở nên quan trọng hơn so với nhóm hàng tươi sống. Một hệ thống có thể theo dõi tồn kho, hạn chế tình trạng bán quá số lượng còn, và phân tích nhịp mua theo từng sản phẩm vì thế có giá trị thực tiễn với cửa hàng.

Từ những lý do trên, nhóm lựa chọn thực hiện đề tài “Xây dựng hệ thống thương mại điện tử bán đồ khô DryFood”.

## 1.2. Mục tiêu của đề tài

Mục tiêu tổng quát của đề tài là xây dựng một hệ thống thương mại điện tử hoàn chỉnh cho mặt hàng đồ khô, hoạt động được trên môi trường cục bộ với cơ sở dữ liệu thật và có minh chứng kiểm thử đi kèm. Cụ thể, đề tài hướng tới các mục tiêu sau.

- Xây dựng khu vực cửa hàng dành cho khách hàng: xem danh sách và chi tiết sản phẩm, tìm kiếm và lọc theo danh mục, sắp xếp theo nhiều tiêu chí, thêm vào giỏ hàng, đặt hàng, xem lịch sử đơn hàng kèm dòng thời gian trạng thái, cập nhật hồ sơ và đổi mật khẩu.
- Xây dựng khu vực quản trị dành cho quản trị viên: bảng điều khiển tổng hợp, quản lý sản phẩm và tồn kho, quản lý hồ sơ khách hàng, quản lý đơn hàng và trạng thái, quản lý mã giảm giá, xuất dữ liệu báo cáo ra tệp CSV.
- Xây dựng phân hệ phân tích dữ liệu bán hàng: phân nhóm khách hàng theo mô hình RFM, tính điểm nguy cơ rời bỏ, dự báo doanh thu, dự báo nhu cầu theo sản phẩm và gợi ý sản phẩm liên quan trên cơ sở dữ liệu đơn hàng thật.
- Xây dựng trợ lý ảo trả lời câu hỏi thường gặp và tra cứu tình trạng đơn hàng, có khả năng diễn đạt lại câu trả lời bằng mô hình ngôn ngữ lớn nhưng không cho phép mô hình tạo ra số liệu mới.
- Kiểm chứng hệ thống bằng kiểm thử đơn vị ở phía máy chủ, kiểm thử tích hợp qua giao tiếp HTTP thật trên ứng dụng đang chạy, và kiểm thử giao diện bằng công cụ điều khiển trình duyệt tự động.

## 1.3. Đối tượng và phạm vi nghiên cứu

### 1.3.1. Đối tượng nghiên cứu

Đối tượng nghiên cứu của đề tài gồm hai phần gắn với nhau. Phần thứ nhất là quy trình nghiệp vụ bán hàng trực tuyến cho mặt hàng đồ khô: từ lúc khách hàng tìm sản phẩm, kiểm tra tồn kho, đặt hàng, tới lúc quản trị viên xử lý đơn và cập nhật trạng thái. Phần thứ hai là các phương pháp phân tích dữ liệu bán hàng có thể áp dụng trên chính dữ liệu phát sinh từ quy trình đó, bao gồm phân nhóm khách hàng theo RFM, tính điểm nguy cơ rời bỏ, và dự báo chuỗi thời gian ở mức thống kê.

### 1.3.2. Phạm vi nghiên cứu

Phạm vi chức năng của hệ thống được giới hạn trong hai vai trò người dùng là Khách hàng và Quản trị viên. Trong mã nguồn, hai vai trò này tương ứng với hai giá trị của `User.Role` là `CUSTOMER` và `ADMIN`; ngoài ra hệ thống có trạng thái khách chưa đăng nhập, tức là không có phiên làm việc. Nhóm không xây dựng vai trò người giao hàng hay nhân viên kho, bởi việc bổ sung các vai trò này đòi hỏi thay đổi mô hình dữ liệu và luồng nghiệp vụ vượt ra ngoài khuôn khổ một khóa luận tốt nghiệp. Mục 1.5 trình bày rõ các mục tiêu chức năng mà hệ thống hiện chưa đáp ứng.

Phạm vi dữ liệu của đề tài là cơ sở dữ liệu phát triển cục bộ trên máy của nhóm. Toàn bộ số liệu xuất hiện trong báo cáo được sinh từ lớp `config/DataSeeder` hoặc từ dữ liệu thử do nhóm tạo ra trong quá trình kiểm thử. Báo cáo không sử dụng bất kỳ dữ liệu kinh doanh thật nào, không truy cập bản triển khai trên dịch vụ đám mây và không kết nối tới cơ sở dữ liệu sản xuất. Điều này vừa bảo đảm yêu cầu về an toàn thông tin, vừa là một giới hạn cần nêu rõ: các kết luận về phân tích dữ liệu trong báo cáo chỉ có giá trị đối với tập dữ liệu mô phỏng đã dùng, không phải kết luận về hành vi của khách hàng thật.

Phạm vi kỹ thuật của đề tài được giới hạn ở một số lựa chọn cụ thể. Phía máy chủ dùng Java 21 với Spring Boot; phía trình duyệt dùng React; cơ sở dữ liệu là MySQL. Phần phân tích dữ liệu được viết hoàn toàn bằng Java dưới dạng các thuật toán thống kê, không huấn luyện mô hình học máy và không dùng Python. Thành phần được gọi là “AI” trong hệ thống chỉ gồm lời gọi tới API Chat Completions của OpenAI và đóng vai trò diễn đạt lại nội dung đã được tính bằng luật.

## 1.4. Phương pháp thực hiện

Nhóm thực hiện đề tài theo bốn bước nối tiếp nhau, mỗi bước đều để lại sản phẩm trung gian có thể kiểm tra được.

1. Khảo sát mã nguồn và lập bảng dữ kiện. Nhóm đọc trực tiếp mã nguồn phía máy chủ và phía trình duyệt, đọc tệp cấu hình `pom.xml` và `package.json`, và trích xuất lược đồ cơ sở dữ liệu từ chính cơ sở dữ liệu đang chạy thay vì từ chú thích trong mã. Kết quả của bước này là một bảng dữ kiện ghi lại số lượng tệp, số dòng mã, danh sách 46 điểm cuối API, danh sách 11 bảng dữ liệu và kiểu dữ liệu của từng cột. Mọi khẳng định trong báo cáo về sau đều phải truy ngược được về bảng dữ kiện này; nếu không truy ngược được thì nhóm không đưa vào báo cáo.

2. Mô hình hóa hệ thống bằng UML. Từ bảng dữ kiện, nhóm vẽ sáu sơ đồ use case, mười lăm sơ đồ tuần tự, một sơ đồ thực thể liên kết và hai sơ đồ lớp. Mỗi sơ đồ tuần tự được đối chiếu lại với mã nguồn của đúng luồng nghiệp vụ mà nó mô tả, kể cả mã trạng thái HTTP trả về và thứ tự các lời gọi cơ sở dữ liệu. Cách làm này đã giúp phát hiện và loại bỏ một số chi tiết sai trong bản nháp đầu, chẳng hạn việc mô tả quyền truy cập bị từ chối bằng mã 403 trong khi mã nguồn trả về 401.

3. Triển khai và chạy thử trên môi trường cục bộ. Nhóm khởi động máy chủ ứng dụng và máy chủ phát triển giao diện, tạo tài khoản thử và dữ liệu thử trong cơ sở dữ liệu phát triển. Nhóm không sửa bất kỳ tệp mã nguồn nào và không sửa hay xóa bài kiểm thử nào để làm cho kết quả đẹp hơn; toàn bộ tệp do nhóm tạo ra chỉ nằm trong thư mục tài liệu của khóa luận.

4. Kiểm thử và ghi nhận kết quả. Nhóm chạy bộ kiểm thử đơn vị sẵn có của dự án, viết thêm một bộ kiểm thử tích hợp gọi trực tiếp các điểm cuối API bằng HTTP, và viết một kịch bản điều khiển trình duyệt để chụp ảnh giao diện thật. Kết quả của cả ba lần chạy được lưu lại nguyên văn làm minh chứng, kể cả các trường hợp thất bại hoặc các điểm cuối chưa được cài đặt.

## 1.5. Bố cục báo cáo

Ngoài phần mở đầu, phần kết luận và phần phụ lục, báo cáo gồm bốn chương.

- **Chương 1. Tổng quan về đề tài** trình bày lý do chọn đề tài, mục tiêu, đối tượng, phạm vi, phương pháp thực hiện và bố cục của báo cáo.
- **Chương 2. Cơ sở lý thuyết và công nghệ sử dụng** trình bày các khái niệm nền tảng của một hệ thống thương mại điện tử, các công nghệ đã dùng ở phía máy chủ và phía trình duyệt, cơ chế xác thực và phân quyền của hệ thống, các phương pháp phân tích dữ liệu khách hàng, và vai trò của mô hình ngôn ngữ lớn trong trợ lý ảo.
- **Chương 3. Phân tích và thiết kế hệ thống** trình bày khảo sát yêu cầu, xác định tác nhân, sáu sơ đồ use case, mười lăm kịch bản tuần tự, thiết kế dữ liệu và thiết kế lớp.
- **Chương 4. Triển khai và đánh giá** trình bày môi trường triển khai, cấu trúc mã nguồn thực tế, giao diện người dùng đã chạy được, kết quả kiểm thử ở ba mức và phần đánh giá gồm kết quả đạt được, hạn chế và so sánh với mục tiêu ban đầu.

Phần **Kết luận** tóm tắt kết quả và nêu hướng phát triển. Phần **Tài liệu tham khảo** liệt kê các nguồn đã thực sự dùng. Phần **Phụ lục** chứa bảng đầy đủ 46 điểm cuối API, hướng dẫn chạy hệ thống trên máy cục bộ và trích đoạn nguyên văn kết quả kiểm thử.

## 1.6. Những nội dung chưa được hệ thống đáp ứng

Để báo cáo phản ánh đúng hiện trạng, nhóm nêu rõ ngay từ chương đầu những mục tiêu chức năng thường gặp trong một hệ thống thương mại điện tử nhưng chưa có trong mã nguồn hiện tại. Các mục này được ghi kèm nhãn `[CẦN XÁC NHẬN]` ở những chỗ được nhắc tới trong các chương sau, và không được mô tả như thể đã hoạt động.

- **Vai trò người giao hàng và nhân viên kho.** Hệ thống chỉ có hai vai trò `CUSTOMER` và `ADMIN`. Không có trường dữ liệu nào trên đơn hàng để ghi người giao, không có điểm cuối API để phân công giao hàng. `[CẦN XÁC NHẬN: nhóm chưa bổ sung vai trò người giao hàng trong phạm vi khóa luận]`
- **Quy trình liên hệ giữa khách hàng và cửa hàng.** Không có thực thể `Contact`, không có bảng dữ liệu, không có điểm cuối API và không có trang quản trị tương ứng. Những gì đang có chỉ là nội dung tĩnh về kênh liên hệ hiển thị trên giao diện. `[CẦN XÁC NHẬN: chưa có chức năng quản lý liên hệ]`
- **Thống kê doanh thu theo tháng.** Bảng điều khiển chỉ tổng hợp doanh thu bảy ngày gần nhất và doanh thu hôm nay; phân hệ phân tích nhóm dữ liệu theo ngày với cửa sổ tối đa 90 ngày. Không có truy vấn nhóm theo tháng. `[CẦN XÁC NHẬN: thay bằng thống kê theo ngày trong phạm vi 7 tới 90 ngày]`
- **Quản lý tài khoản đăng nhập.** Trang quản trị khách hàng thao tác trên hồ sơ khách hàng, không thao tác trên tài khoản đăng nhập: không có danh sách tài khoản, không có chức năng khóa tài khoản và không có chức năng đặt lại mật khẩu. `[CẦN XÁC NHẬN: chưa có chức năng quản lý tài khoản]`
- **Quên mật khẩu.** Hệ thống chỉ cho đổi mật khẩu khi người dùng cung cấp đúng mật khẩu cũ. Không có luồng khôi phục qua thư điện tử. `[CẦN XÁC NHẬN: chưa có chức năng khôi phục mật khẩu]`
- **Cổng thanh toán trực tuyến.** Phương thức thanh toán `TRANSFER` hiện chỉ là một nhãn lưu trong đơn hàng, không kết nối tới bất kỳ cổng thanh toán nào. `[CẦN XÁC NHẬN: chưa tích hợp cổng thanh toán]`
- **Giỏ hàng lưu phía máy chủ.** Giỏ hàng chỉ tồn tại trong bộ nhớ trình duyệt và được lưu vào `localStorage`; cơ sở dữ liệu không có bảng giỏ hàng. `[CẦN XÁC NHẬN: giỏ hàng được thiết kế ở phía máy khách]`

Việc nêu rõ những khoảng trống này ngay từ đầu giúp người đọc phân biệt được đâu là phần hệ thống thực sự làm được và đâu là phần còn để ngỏ, thay vì phải suy đoán từ cách hành văn ở các chương sau.
