# Báo cáo tổng kết — 5 chức năng bổ sung

Ngày hoàn thành: xem `git log`. Nhánh `master`, **chưa push** (việc đẩy code là của
anh/chị).

> **Phạm vi:** báo cáo này nói về **đợt 1** (5 chức năng). Đợt 2 — "xác nhận đơn,
> giao hàng mô phỏng, khoảng cách thật, QR theo đơn" — có báo cáo riêng ở
> [`06_giao_hang_mo_phong.md`](06_giao_hang_mo_phong.md), gồm danh sách giá trị mặc
> định và việc cần duyệt của riêng nó.

## 1. Trạng thái từng chức năng

| # | Chức năng | Trạng thái | Commit |
|---|---|---|---|
| — | Nền tảng dùng chung | xong | `eb3abab` |
| 1 | Khách tự hủy đơn khi chưa giao | xong | `5d01227` |
| 2 | Chính sách đổi trả phải đồng ý mới đặt được đơn | xong | `04b25d4` |
| 3 | Theo dõi đơn trên bản đồ | xong | `f04eea6` |
| 4 | Thanh toán QR chuyển khoản + đối soát | xong | `ef5668c` |
| 5 | Voucher đề xuất theo hạng tài khoản | xong | `36bcb65` |

Tất cả commit là commit cục bộ trên nhánh `master`, đúng yêu cầu "mỗi chức năng một
commit riêng". Không tạo nhánh mới, không push, không `reset --hard`, không
`checkout -- .`, không `clean`.

### Kết quả kiểm thử (số thật)

- `mvn test`: **132 test, 0 failures, 0 errors**. BUILD SUCCESS.
- `npm run build`: **thành công**. `index-*.js` ≈ 1.174 kB (gzip ≈ 329 kB).
  Vite cảnh báo chunk > 500 kB — cảnh báo này có từ trước, không phải lỗi.
- Kiểm chứng thủ công trên trình duyệt thật (backend + MySQL thật, không phải H2)
  cho cả 5 chức năng; chi tiết trong tài liệu từng chức năng.

### Việc cần anh/chị quyết trước khi push

Mục 2 liệt kê **mọi** giá trị mặc định và placeholder đã đặt. Mục 3 là các điểm
chưa làm và lý do. Mục 4 là phần trung thực về phạm vi commit.

---

## 2. Mọi giá trị mặc định / placeholder cần duyệt

Đề bài yêu cầu: giá trị nghiệp vụ lấy từ cấu hình, chưa có thì để placeholder rõ
ràng, và **liệt kê hết ra để duyệt**. Dưới đây là toàn bộ.

### 2.1 Chính sách đổi trả (chức năng 2)

`backend/src/main/resources/application.properties`:

| Khoá | Giá trị đang đặt | Ghi chú |
|---|---|---|
| `app.return-policy.version` | `2026-01` | **Tự đặt.** Đổi khi nội dung chính sách thay đổi. |
| `app.return-policy.days` | `7` | **Tự đặt.** Số ngày đổi trả. |
| `app.return-policy.condition` | "Sản phẩm còn nguyên seal, còn hoá đơn, lỗi do nhà sản xuất hoặc giao sai mặt hàng." | **Tự soạn.** Cần duyệt lại câu chữ. |
| `app.return-policy.process` | "Liên hệ hotline để thông báo, cửa hàng xác nhận điều kiện, gửi hàng về để kiểm tra, đổi sản phẩm hoặc hoàn tiền." | **Tự soạn.** Cần duyệt lại câu chữ. |

> Để trống một khoá bất kỳ thì API trả `"Đang cập nhật"` thay vì một con số bịa.
> `ReturnPolicyService.isConfigured()` cho biết đã cấu hình thật hay chưa.
>
> **7 ngày** là con số tôi tự chọn theo thông lệ TMĐT Việt Nam. Đây là con số pháp
> lý/nghiệp vụ, **không được coi là đúng** cho tới khi anh/chị xác nhận.

### 2.2 Ngưỡng hạng VIP (chức năng 5)

| Khoá | Giá trị đang đặt | Ghi chú |
|---|---|---|
| `tier.vip.min-total-spent` | `2000000` (2 triệu ₫) | **Tự đặt.** Tổng chi tiêu trong cửa sổ thời gian. |
| `tier.vip.min-orders` | `5` | **Tự đặt.** Số đơn hoàn tất tối thiểu. |
| `tier.vip.window-days` | `365` | **Tự đặt.** Cửa sổ 1 năm. |

Điều kiện VIP = **hoặc** đạt `min-total-spent` **hoặc** đạt `min-orders` trong
`window-days`. Chỉ tính đơn `DELIVERED`; đơn huỷ không tính.
`app.rate-limit.voucher-validate.max=20` / `.window-seconds=60` — **tự đặt**, chống
dò mã giảm giá.

### 2.3 Tài khoản ngân hàng nhận chuyển khoản (chức năng 4)

| Khoá | Giá trị trong source | Ghi chú |
|---|---|---|
| `payment.bank.bin` | `${BANK_BIN:}` — **rỗng** | Mã BIN ngân hàng. |
| `payment.bank.account-no` | `${BANK_ACCOUNT_NO:}` — **rỗng** | Số tài khoản. |
| `payment.bank.account-name` | `${BANK_ACCOUNT_NAME:}` — **rỗng** | Tên chủ tài khoản. |
| `payment.bank.name` | `${BANK_NAME:}` — **rỗng** | Tên ngân hàng hiển thị. |
| `payment.transfer.expire-minutes` | `0` | 0 = **tắt** tự huỷ đơn chuyển khoản quá hạn. |
| `payment.transfer.sweep-ms` | `300000` (5 phút) | Chu kỳ quét đơn quá hạn; chỉ chạy khi `expire-minutes > 0`. |

**Không có giá trị ngân hàng thật nào trong source** — đúng yêu cầu. Điền qua biến
môi trường, xem `.env.example`. Thiếu cấu hình thì API QR trả lỗi cấu hình chứ không
vẽ QR cho một tài khoản bịa.

Test dùng giá trị giả trong `application-test.properties`
(`payment.bank.account-no=0000000001`, `payment.bank.account-name=NGUYEN VAN TEST`)
— chỉ để test chạy được, không phải tiền thật.

### 2.4 Theo dõi đơn trên bản đồ (chức năng 3)

| Khoá | Giá trị đang đặt | Ghi chú |
|---|---|---|
| `shop.location.lat` | `${SHOP_LAT:}` — **rỗng** | **Cố ý rỗng.** Không đoán toạ độ cửa hàng. |
| `shop.location.lng` | `${SHOP_LNG:}` — **rỗng** | **Cố ý rỗng.** |
| `shop.location.name` | `Cửa hàng Dryfood` | Nhãn hiển thị, không phải dữ liệu địa lý. |
| `tracking.geocode.enabled` | `true` | Gọi Nominatim khi tạo đơn. |
| `tracking.geocode.user-agent` | `Dryfood/1.0 (theo doi don hang)` | **Tự đặt.** Nominatim bắt buộc có UA; nên đổi thành email/URL thật của anh/chị. |
| `tracking.geocode.email` | rỗng | Nominatim khuyến nghị điền để họ liên hệ. |
| `tracking.geocode.timeout-seconds` | `5` | **Tự đặt.** |
| `tracking.route.enabled` | `true` | |
| `tracking.route.base-url` | `https://router.project-osrm.org` | Server demo công khai; không dùng cho production tải cao. |
| `tracking.route.timeout-seconds` | `4` | **Tự đặt.** |
| `tracking.route.cache-seconds` | `600` (10 phút) | **Tự đặt.** Cache tuyến để không gọi OSRM mỗi lần xem. |
| `tracking.simulation.enabled` | `false` | **Mặc định TẮT**, đúng đề bài. |
| `tracking.location.min-interval-seconds` | `5` | **Tự đặt.** Chống spam vị trí shipper. |

Vì `shop.location.*` để rỗng, hiện tại bản đồ **chưa có marker kho** và giao diện
ghi rõ lý do. Đây là hành vi đúng theo nguyên tắc "không bịa dữ liệu", không phải
lỗi. Điền toạ độ thật của cửa hàng để có marker kho và tuyến đường đầy đủ.

### 2.5 Danh mục lý do huỷ đơn (chức năng 1)

`OrderCancellationService.CUSTOMER_REASONS` — **tự soạn**, cần duyệt câu chữ:

1. "Đổi ý, không muốn mua nữa"
2. "Đặt nhầm sản phẩm"
3. "Tìm được giá tốt hơn ở nơi khác"
4. "Thay đổi địa chỉ hoặc thời gian nhận hàng"
5. "Lý do khác" (`REASON_OTHER`) — bắt buộc nhập ghi chú, tối đa **200** ký tự
   (`NOTE_MAX_LENGTH = 200`, đúng con số đề bài).

Danh sách này là hằng số trong code, không phải cấu hình. Nếu anh/chị muốn nhân
viên tự sửa lý do mà không cần build lại thì cần chuyển sang cấu hình/bảng — chưa
làm vì ngoài phạm vi.

### 2.6 Các giá trị có sẵn từ trước, không do tôi đặt

Nêu để tránh nhầm lẫn: mã đơn dạng `DH` + `yyyyMMddHHmmssSSS` + 3 số ngẫu nhiên
(`Order.generateCode`, `model/Order.java:199`), `@Scheduled initialDelay = 60_000`,
và bộ dữ liệu mẫu trong `DataSeeder` đều **đã có trước** nhiệm vụ này. Tôi chỉ đọc
và dùng lại.

### 2.7 Biến môi trường trong `.env.example`

Đã tạo `.env.example` ở gốc repo liệt kê **mọi** biến cần điền, giá trị đều để
trống hoặc là giá trị an toàn mặc định: `BANK_BIN`, `BANK_ACCOUNT_NO`,
`BANK_ACCOUNT_NAME`, `BANK_NAME`, `SHOP_LAT`, `SHOP_LNG`, `SHOP_NAME`,
`TRACKING_GEOCODE_ENABLED`, `TRACKING_GEOCODE_UA`, `TRACKING_GEOCODE_EMAIL`,
`TRACKING_ROUTE_ENABLED`, `TRACKING_ROUTE_URL`, `TRACKING_SIMULATION_ENABLED`.

> `.env` **chưa** được thêm vào `.gitignore` vì anh/chị dặn không đụng `.gitignore`.
> Nếu định commit file `.env` thật thì nên tự thêm dòng `.env` vào `.gitignore`
> trước — nếu không, thông tin ngân hàng thật sẽ lọt vào git.

---

## 3. Những gì chưa làm, và vì sao

### 3.1 Có thật, do đề bài cho phép hoặc do dự án chưa có

- **Tra cứu đơn bằng mã khi không đăng nhập** (chức năng 3). Đề bài cho phép làm
  dạng này nhưng chỉ được trả dòng thời gian, không trả vị trí shipper. Dự án
  **không có** endpoint tra cứu đơn bằng mã, nên không có gì để mở rộng. Làm mới
  nghĩa là thêm cả một luồng tra cứu — ngoài phạm vi "chỉ làm các chức năng theo
  yêu cầu". Hiện tại `/api/orders/{id}/tracking` yêu cầu đăng nhập và chỉ chủ đơn
  xem được.
- **Luồng "yêu cầu đổi trả"** (chức năng 2). Đề bài ghi rõ *không* xây trong lần
  này — chỉ hiển thị chính sách và lưu vết. Đã làm đúng như vậy.
- **Gọi API hoàn tiền thật** (chức năng 1). Đề bài ghi rõ *không* gọi trừ khi dự án
  đã có sẵn; dự án chưa có. Đã ghi `refundStatus = PENDING_REVIEW` và hiện nhãn
  "cần hoàn tiền" cho nhân viên.
- **Lịch sử di chuyển của shipper** (chức năng 3). Chỉ lưu vị trí mới nhất. Yêu cầu
  chỉ cần "vị trí shipper", không cần phát lại hành trình.
- **App shipper gửi GPS thật** (chức năng 3). Chưa có app; endpoint
  `POST /api/orders/{id}/shipper-location` để dành cho app đó hoặc nhân viên nhập tay.

### 3.2 Lỗi có sẵn từ trước, không sửa (ngoài phạm vi)

- **Hai nút nổi che góc dưới-phải của mọi modal trên mobile.** Nút liên hệ nhanh ở
  `z-[55]`, nút trợ lý AI ở `z-[60]`, còn modal ở `z-50` — nên hai nút nổi nằm
  trên modal. Lỗi này có trước nhiệm vụ (`ProductDetail.jsx` đã phải dùng `z-[70]`
  để né). Sửa nó sẽ đổi giao diện toàn site; tôi không tự mở rộng phạm vi. Nếu
  anh/chị muốn, cách sửa gọn là nâng modal lên `z-[65]` hoặc hạ hai nút nổi xuống
  dưới `z-50`.
- **Cảnh báo bundle > 500 kB** của Vite: có từ trước, không chặn build.
- **5 lỗ hổng npm** (2 moderate, 3 high): có từ trước, không tự `npm audit fix` vì
  có thể phá vỡ phiên bản thư viện.

### 3.3 Lỗi phát hiện và ĐÃ sửa trong quá trình làm

- **`orders.version` NULL trên dòng cũ** → mọi thao tác ghi trên đơn cũ trả 500
  `Could not commit JPA transaction`. Nguyên nhân: `@Version` thêm ở chức năng 4,
  `ddl-auto=update` tạo cột với `DEFAULT NULL`. Đã sửa bằng `SchemaFixups` backfill
  `version = 0` lúc khởi động (idempotent), giữ nguyên `@Version` để không mất khoá
  lạc quan của luồng đối soát thanh toán. Có test khoá hành vi.
- **JPQL nhúng literal enum lồng nhau** (`Order.PaymentStatus.PAID`) không hợp lệ
  → sửa bằng truyền qua `@Param`. Có test chạy JPQL thật trên H2.
- **`Voucher.isValid()` NPE** khi `startAt`/`endAt` null — lỗi có sẵn, sửa tại gốc
  hàm thay vì vá từng chỗ gọi.
- **Nhãn "Cập nhật lúc" đè lên dòng bản quyền OpenStreetMap** của Leaflet — thấy
  khi chạy thử thật, đã chuyển lên góc trên-phải.

---

## 4. Phần trung thực về phạm vi commit

Đề bài yêu cầu mỗi chức năng một commit riêng. Thực tế có **hai chỗ chồng lấn**, nêu
rõ để anh/chị không bị bất ngờ khi xem `git log`:

1. **Commit chức năng 4 (`ef5668c`) có chứa một phần code của chức năng 1.** Lý do:
   cả hai chức năng dùng chung một pipeline huỷ đơn (`OrderCancellationService`,
   `POST /api/orders/{id}/cancel`). Dựng riêng hai pipeline huỷ đơn song song sẽ là
   thiết kế tồi — trạng thái đơn, hoàn tồn kho, hoàn lượt voucher phải đi qua đúng
   một đường. Chức năng 4 cần huỷ đơn để làm "tự huỷ đơn chuyển khoản quá hạn", nên
   pipeline ra đời ở đó. Commit chức năng 1 (`5d01227`) sau đó bổ sung phần riêng
   của nó: lý do huỷ bắt buộc, modal, hiển thị cho nhân viên, xử lý hoàn tiền.
   **Về mặt chức năng, cả hai đều đầy đủ và đã test.** Về mặt "mỗi chức năng đúng
   một commit", đây là chỗ không sạch tuyệt đối.
2. **Commit nền tảng `eb3abab`** là commit thứ sáu, ngoài 5 commit chức năng. Đề
   bài có cho phép: *"tổng cộng 5 commit, thêm commit nền tảng nếu cần"*. Nó chứa
   lịch sử trạng thái có người thực hiện (`actorType`/`actorName`), kiểu tiền, và
   hai mã lỗi 403/409 — cả 5 chức năng đều dùng.

Ngoài ra: file `.gitignore` đang có thay đổi **từ trước** nhiệm vụ và `docs/thesis/`
là thư mục chưa track có từ trước. Tôi **không** đụng vào cả hai, và mọi commit đều
`git add` theo đường dẫn cụ thể nên hai thứ này không lọt vào commit nào.

---

## 5. Cách chạy lại để tự kiểm chứng

```bash
# Backend — cần MySQL đang chạy ở 127.0.0.1:3306, database dryfood
cd backend
JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.4.101-hotspot" \
  ./mvnw-dl/apache-maven-3.9.9/bin/mvn -o spring-boot:run

# Chạy test (không cần MySQL, dùng H2 in-memory)
JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.4.101-hotspot" \
  ./mvnw-dl/apache-maven-3.9.9/bin/mvn -o test

# Frontend
cd frontend
npm run dev      # http://localhost:5173
npm run build
```

Tài khoản dữ liệu mẫu để thử tay:

| Vai trò | Email | Mật khẩu |
|---|---|---|
| Quản trị | `admin@dryfood.vn` | `admin123` |
| Khách | `khach2@dryfood.vn` | `customer2` |

Đơn dùng để thử theo dõi bản đồ: đơn **149** của `khach2` (trạng thái đang giao, đã
có toạ độ điểm giao và vị trí shipper).

## 6. Tóm lại cần anh/chị làm

1. Duyệt các giá trị ở **mục 2** — đặc biệt `app.return-policy.days = 7` và bộ
   `tier.vip.*` (2 triệu / 5 đơn / 365 ngày), vì đây là con số nghiệp vụ tôi tự đặt.
2. Điền `BANK_*` và `SHOP_LAT/LNG` thật qua biến môi trường trước khi chạy thật.
3. Cân nhắc thêm `.env` vào `.gitignore` trước khi commit file `.env` thật.
4. Tự `git push` khi đã hài lòng.
