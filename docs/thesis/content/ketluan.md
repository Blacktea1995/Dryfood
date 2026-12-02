# KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN

## 1. Kết quả đạt được

Khóa luận đã xây dựng được một hệ thống thương mại điện tử cho mặt hàng đồ khô với tên gọi DryFood, chạy được trên môi trường cục bộ, có cơ sở dữ liệu quan hệ đầy đủ và có minh chứng kiểm thử ở ba mức.

Về mặt chức năng, hệ thống cung cấp bốn mươi sáu điểm cuối API chia thành mười nhóm, phục vụ hai vai trò người dùng là khách hàng và quản trị viên. Khu vực cửa hàng cho phép khách xem và tìm kiếm sản phẩm, quản lý giỏ hàng, đặt hàng với mã giảm giá, theo dõi đơn qua dòng thời gian trạng thái, cập nhật hồ sơ và đổi mật khẩu. Khu vực quản trị cho phép quản trị viên theo dõi số liệu tổng hợp, quản lý sản phẩm và tồn kho, quản lý hồ sơ khách hàng, xử lý đơn hàng, quản lý mã giảm giá và xuất dữ liệu ra tệp CSV.

Về mặt phân tích dữ liệu, hệ thống cài đặt năm nhóm thuật toán bằng Java: phân nhóm khách hàng theo mô hình RFM với bảy quy tắc có thứ tự ưu tiên, tính điểm nguy cơ rời bỏ theo thang một trăm với ba mức và gợi ý hành động tương ứng, dự báo doanh thu theo hai cách độc lập, dự báo nhu cầu theo từng sản phẩm trong cửa sổ sáu mươi ngày, và gợi ý sản phẩm dựa trên tần suất đồng mua. Công cụ dự báo chuỗi thời gian cài đặt bốn phương pháp, tự chọn phương pháp có sai số nhỏ nhất bằng kiểm chứng lùi và tính khoảng tin cậy cho từng điểm dự báo.

Về mặt kiến trúc, hệ thống có một điểm đáng chú ý là cách xử lý thành phần gọi là trí tuệ nhân tạo. Thay vì để mô hình ngôn ngữ lớn tự sinh ra số liệu, hệ thống tính toàn bộ số liệu bằng tầng luật trước, đưa số liệu đã tính vào chỉ dẫn cho mô hình, rồi kiểm tra chéo kết quả mô hình trả về với mốc tính bằng Java và với số đếm từ cơ sở dữ liệu. Kết quả lệch quá một ngưỡng cho trước bị loại và hệ thống dùng kết quả của tầng luật. Cách làm này biến yêu cầu về tính trung thực số liệu thành một bước bắt buộc trong luồng xử lý thay vì một lời nhắc trong chỉ dẫn.

Về mặt kiểm chứng, khóa luận đã thực hiện ba mức kiểm thử trên hệ thống đang chạy. Mức đơn vị chạy mười sáu bài kiểm thử có sẵn của dự án và không có bài nào thất bại. Mức tích hợp gửi sáu mươi tám yêu cầu HTTP thật và cả sáu mươi tám đều đạt kỳ vọng, bao gồm cả năm yêu cầu cố ý kiểm tra hành vi lỗi. Mức giao diện chạy một kịch bản điều khiển trình duyệt tự động qua toàn bộ các luồng chính và tạo ra hai mươi mốt ảnh chụp làm minh chứng. Toàn bộ log và báo cáo được lưu nguyên văn.

Về mặt tài liệu, khóa luận đã tạo ra hai mươi bốn sơ đồ UML gồm sáu sơ đồ use case, mười lăm sơ đồ tuần tự, một sơ đồ thực thể liên kết và hai sơ đồ lớp, tất cả đều được đối chiếu với mã nguồn thật. Quá trình đối chiếu đã phát hiện và sửa một số điểm mô tả sai trong bản nháp ban đầu, trong đó có việc hủy đơn hàng thật sự hoàn lại tồn kho và việc truy cập trái phép trả về mã 404 chứ không phải 403.

## 2. Hạn chế

Bên cạnh kết quả đạt được, khóa luận còn những hạn chế cần được nêu thẳng thắn.

Hạn chế thứ nhất về phạm vi chức năng: hệ thống chỉ có hai vai trò người dùng và chưa có các vai trò vận hành như người giao hàng hay nhân viên kho. Điều này có nghĩa là quy trình xử lý đơn hàng dừng ở việc cập nhật trạng thái, chưa có bước phân công và xác nhận giao hàng.

Hạn chế thứ hai về tính nhất quán giữa hai phía: lớp gọi API của giao diện khai báo sáu hàm tương ứng với các đường dẫn phân tích chưa được cài đặt ở máy chủ. Một trong sáu hàm được một màn hình gọi tới và gây ra khu vực trống trên giao diện; năm hàm còn lại là mã thừa. Đây là lỗi lệch hợp đồng giữa hai phía, không phải thiếu logic nghiệp vụ.

Hạn chế thứ ba về ràng buộc nghiệp vụ: thao tác chuyển trạng thái đơn hàng không có bảng chuyển trạng thái hợp lệ, nên về mặt kỹ thuật có thể chuyển từ trạng thái đã giao về trạng thái chờ xử lý. Trong vận hành thật, một sơ hở như vậy có thể bị lợi dụng để thay đổi lịch sử đơn hàng.

Hạn chế thứ tư về kiểm thử: bộ kiểm thử đơn vị có sẵn chỉ bao phủ bốn vùng phân tích, chưa có bài kiểm thử nào cho các lớp dịch vụ nghiệp vụ chính như tạo đơn hàng, áp dụng mã giảm giá hay tạo đánh giá. Bộ kiểm thử tích hợp do nhóm viết bù đắp được một phần nhưng chủ yếu so sánh mã trạng thái, ít kiểm tra nội dung phản hồi.

Hạn chế thứ năm về giá trị của số liệu: toàn bộ số liệu trong báo cáo được tính trên tập dữ liệu mô phỏng do lớp sinh dữ liệu tạo ra, không phải dữ liệu kinh doanh thật. Vì vậy các kết luận về phân nhóm khách hàng và dự báo chỉ có giá trị minh họa phương pháp, không phản ánh hành vi mua thật.

Hạn chế thứ sáu về phương pháp phân tích: các ngưỡng phân nhóm RFM được chọn cố định thay vì hiệu chỉnh theo phân bố dữ liệu, và phương pháp dự báo nhu cầu theo sản phẩm giả định tốc độ bán kỳ tới bằng kỳ trước, bỏ qua xu hướng và mùa vụ. Hai giả định này chấp nhận được ở mức minh họa nhưng cần được cải thiện trước khi dùng cho quyết định nhập hàng thật.

Hạn chế thứ bảy về bảo mật: sau khi người dùng đổi mật khẩu, phiên đăng nhập hiện tại vẫn còn hiệu lực. Hệ thống cũng chưa có chức năng khôi phục mật khẩu và chưa có giới hạn số lần đăng nhập sai.

## 3. Hướng phát triển

Từ những hạn chế đã nêu, nhóm đề xuất bảy hướng phát triển được sắp xếp theo thứ tự ưu tiên dựa trên tỉ lệ giữa giá trị mang lại và công sức bỏ ra.

**Hoàn thiện hợp đồng giữa hai phía.** Việc đầu tiên cần làm là bổ sung các điểm cuối còn thiếu hoặc sửa lớp gọi API của giao diện để dùng đúng điểm cuối đã có. Đây là công việc nhỏ nhưng loại bỏ được hạn chế nghiêm trọng nhất về mặt chức năng.

**Thêm ràng buộc cho vòng đời đơn hàng.** Cần khai báo một bảng chuyển trạng thái hợp lệ và từ chối các bước chuyển không hợp lệ, đồng thời ghi lý do từ chối vào phản hồi. Việc này bảo vệ tính toàn vẹn của lịch sử đơn hàng.

**Mở rộng mô hình vai trò.** Cần thêm vai trò người giao hàng và nhân viên kho, kèm trường ghi nhận người phụ trách trên đơn hàng và các điểm cuối để phân công, xác nhận giao hàng. Đây là thay đổi lớn nhất về mô hình dữ liệu trong danh sách này.

**Bổ sung kiểm thử cho lớp dịch vụ nghiệp vụ.** Cần viết bài kiểm thử cho các luồng tạo đơn hàng với các trường hợp thiếu hàng, áp mã giảm giá với các trường hợp mã hết hạn và chưa đạt giá trị tối thiểu, và tạo đánh giá với hai nhánh điều kiện khác nhau. Đây là những luồng có nhiều ràng buộc nhất và hiện chưa có kiểm thử đơn vị nào.

**Cải thiện phương pháp phân tích.** Cần hiệu chỉnh các ngưỡng RFM theo phân vị của dữ liệu thay vì dùng ngưỡng cố định, và bổ sung thành phần xu hướng cùng mùa vụ vào dự báo nhu cầu. Khi có dữ liệu thật, cần đánh giá lại các giả định hiện tại trước khi dùng kết quả cho quyết định nhập hàng.

**Tăng cường bảo mật.** Cần thu hồi toàn bộ phiên khi đổi mật khẩu, thêm chức năng khôi phục mật khẩu qua thư điện tử, và giới hạn số lần đăng nhập sai trên mỗi tài khoản trong một khoảng thời gian.

**Tách nhỏ các tệp mã nguồn lớn.** Cần tách lớp điều phối phân tích thành các lớp nhỏ hơn theo từng nhóm số liệu, và tách phần xuất dữ liệu thành một lớp dịch vụ riêng để khôi phục tính nhất quán của kiến trúc phân tầng.

## 4. Kết luận chung

Khóa luận đã hoàn thành mục tiêu xây dựng một hệ thống thương mại điện tử hoạt động được cho mặt hàng đồ khô, có đủ chức năng ở cả khu vực khách hàng và khu vực quản trị, có phần phân tích dữ liệu bán hàng được cài đặt bằng thuật toán thống kê và có minh chứng kiểm thử ở ba mức.

Điểm đáng ghi nhận nhất của khóa luận không nằm ở số lượng chức năng mà nằm ở cách nhóm xử lý yêu cầu về tính trung thực. Mọi khẳng định trong báo cáo đều được đối chiếu với mã nguồn hoặc với kết quả chạy thật. Những mục tiêu chức năng thường gặp nhưng chưa có trong mã nguồn đều được ghi rõ bằng nhãn cần xác nhận thay vì được mô tả như đã hoạt động. Những điểm khác biệt giữa tài liệu dự án và mã nguồn đều được nêu ra thay vì che đi. Những hạn chế của chính các bộ kiểm thử do nhóm viết cũng được ghi lại.

Cách làm này khiến báo cáo có phần khiêm tốn hơn so với việc chỉ liệt kê những gì chạy được, nhưng nó bảo đảm rằng người đọc có thể tin vào những gì báo cáo khẳng định. Với một sản phẩm phần mềm, việc biết chính xác hệ thống làm được gì và chưa làm được gì có giá trị thực tiễn cao hơn một danh sách chức năng dài mà không kiểm chứng được.
