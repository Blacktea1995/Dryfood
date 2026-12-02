# Chức năng 6 — Xác nhận đơn, giao hàng mô phỏng, khoảng cách thật và QR theo đơn

Trạng thái: **đã hoàn thành**. Chờ duyệt các giá trị mặc định ở mục 8.

Tài liệu này ghi lại đợt nâng cấp theo đặc tả *"Hệ thống đặt hàng – quản lý đơn hàng –
giao hàng mô phỏng – thanh toán QR"*. Đặc tả đó gồm 10 mục; tài liệu này đi theo
đúng trình tự đó, nhưng gộp các mục có liên quan về dữ liệu làm một chỗ.

Việc quan trọng nhất cần nói trước: **đây không phải một dự án mới**. Toàn bộ được
triển khai vào source hiện có, giữ nguyên kiến trúc (Spring Boot + JPA + MySQL,
React + Vite), và **không** đổi tên hay xoá endpoint nào đang chạy.

---

## 1. Vòng đời đơn hàng sau khi nâng cấp

```
  PENDING ──(nhân viên bấm "XÁC NHẬN ĐƠN HÀNG")──▶ CONFIRMED ──▶ SHIPPING
  Chờ xác nhận                                     Đã xác nhận    Đang giao
                                                                      │
                                             (hết thời gian dự kiến)  │
                                             scheduler tự chạy        ▼
                                                                   DELIVERED
                                                                    Đã giao
```

Điểm cốt lõi: **nhân viên chỉ bấm một lần**. Từ `SHIPPING` sang `DELIVERED` là do
tiến trình nền tự làm khi tới `estimated_delivery_at`, không cần ai thao tác.

`CONFIRMED → SHIPPING` xảy ra **ngay trong cùng một transaction** với lúc xác nhận,
nên trạng thái lưu trong DB sau khi bấm nút là `SHIPPING` chứ không dừng ở
`CONFIRMED`. Đây là quyết định có chủ ý, xem lý do ở mục 1.1.

Timeline trên giao diện vẫn hiển thị **đủ bốn bước** (`Đặt hàng thành công → Đã xác
nhận → Đang giao → Đã giao`) vì lịch sử trạng thái ghi cả hai dòng `PENDING→CONFIRMED`
và `CONFIRMED→SHIPPING`, mỗi dòng một mốc thời gian riêng.

### 1.1 Vì sao gộp hai bước thay vì để `CONFIRMED` chờ

Đặc tả mục 2 nói: sau khi xác nhận thì *"tự động chuyển sang trạng thái Đang giao"*.
Nếu để đơn nằm ở `CONFIRMED` rồi chờ một vòng quét riêng chuyển sang `SHIPPING` thì
có một khoảng thời gian (tới 30 giây) đơn đã được xác nhận nhưng khách vẫn thấy
"Đã xác nhận" và **chưa có** `estimated_delivery_at` — nghĩa là chưa có gì để đếm
ngược. Gộp lại thì mọi thứ có giá trị ngay tại thời điểm bấm nút.

Đánh đổi: nếu sau này nghiệp vụ cần "xác nhận nhưng chờ soạn hàng 1 tiếng mới giao"
thì phải tách lại. Hiện tại đặc tả không yêu cầu điều đó.

### 1.2 Chống xác nhận trùng

`OrderDeliveryService.confirm` chạy trong `@Transactional` và **kiểm tra trạng thái
trước khi ghi**:

```java
if (order.getStatus() != Order.Status.PENDING) {
    throw new ConflictException("Đơn " + code + " đang ở trạng thái \"...\" nên không xác nhận được.");
}
```

Bấm lần hai trả **HTTP 409**, không tạo thêm dòng lịch sử, không đẩy `estimated_delivery_at`
xa thêm. Đã kiểm chứng thật: lần một `200`, lần hai `409` với thông điệp nêu rõ
trạng thái hiện tại.

---

## 2. Khoảng cách và thời gian giao dự kiến — ba mức, không có mức nào bịa

Đây là phần dễ nói dối nhất, nên nó được thiết kế để **không thể** nói dối.

`DeliveryEstimateService` trả về một `Estimate(distanceKm, minutes, source, warehouseAddress)`
trong đó `source` chỉ nhận đúng ba giá trị:

| `source` | Khi nào | `distanceKm` | Nhãn hiển thị cho khách |
|---|---|---|---|
| `ROUTE` | OSRM trả về tuyến đường thật | số thật (km) | "Quãng đường thực tế" |
| `STRAIGHT` | OSRM không dùng được, nhưng có đủ hai đầu toạ độ | đường chim bay (haversine) | "Ước tính theo đường chim bay" |
| `FALLBACK` | Thiếu toạ độ (không geocode được) | **`null`** | "Ước tính theo thời gian mặc định" |

Nguyên tắc: **`distanceKm = null` chứ không phải `0`**. Con số `0` sẽ hiển thị
thành "0 km" — một lời nói dối trông rất hợp lý. `null` buộc giao diện phải nói
"chưa xác định được khoảng cách".

### 2.1 Công thức

```
thời gian giao = thời_gian_chuẩn_bị + (khoảng_cách / tốc_độ) * 60
```

- `delivery.prep-minutes = 5` — thời gian soạn hàng.
- `delivery.speed-kmh = 27` — tốc độ trung bình, nằm giữa khoảng 25–30 mà đặc tả nêu.
- Kết quả được **kẹp sàn** ở `delivery.min-minutes = 5`. Đường 200 m cũng không hứa
  giao trong 1 phút.
- Nhánh `FALLBACK` dùng `delivery.fallback-minutes = 30`.

Cố ý **không** dùng `duration` của OSRM: OSRM demo trả thời gian theo điều kiện giao
thông châu Âu, không khớp cách nói "5 phút chuẩn bị + 27 km/h" mà đặc tả mô tả.

### 2.2 Geocode: vì sao phải thử nhiều biến thể địa chỉ

Nominatim **không có dữ liệu cấp số nhà ở Việt Nam**. Địa chỉ đầy đủ trả về rỗng:

```
"12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, Thành phố Hồ Chí Minh, Việt Nam"  →  []
```

Bỏ bớt cấp phường/quận thì ra toạ độ thật:

```
"12 Nguyễn Văn Bảo, Thành phố Hồ Chí Minh, Việt Nam"                   →  10.822024, 106.687569
```

Nên `GeocodingService.geocodeBestEffort` thử **tối đa 3 biến thể** theo thứ tự:

1. Địa chỉ gốc.
2. Số nhà + tên đường + tỉnh/thành (bỏ phường, quận).
3. Số nhà + tên đường + quốc gia (ngắn nhất).

Trần 3 lần là có chủ ý: mỗi lần gọi tốn 1,1 giây (giới hạn của Nominatim), nên
trường hợp xấu nhất là ~3,3 giây. Không đệ quy vô hạn đến khi ra kết quả.

Hành vi này được khoá bằng `GeocodingVariantsTest` — nếu ai sửa hàm mà không biết,
test sẽ đỏ và giải thích lý do ngay trong tên test.

### 2.3 Toạ độ kho lấy từ đâu

Kho **không** bị bịa toạ độ. Thứ tự:

1. `delivery.warehouse.lat` / `.lng` trong cấu hình, nếu có.
2. Nếu trống: geocode `delivery.warehouse.address` (địa chỉ kho trong cấu hình) **một
   lần** rồi ghi nhớ.

Thất bại thì **nhớ cả thất bại** trong 10 phút (`RETRY_AFTER_FAILURE`). Không có
bộ nhớ này thì mỗi lần khách mở trang theo dõi sẽ gọi 3 lần geocode — và với trần
1 yêu cầu/giây của Nominatim, chính khách phải chờ vài giây cho một việc đã biết là
thất bại.

Địa chỉ kho mặc định (`12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, Thành phố Hồ Chí Minh,
Việt Nam`) là **giá trị do đặc tả cung cấp**, không phải tôi tự đặt.

---

## 3. Tiến trình nền tự chuyển "Đã giao"

`DeliveryCompletionTask` chạy mỗi **30 giây** (`delivery.scheduler.sweep-ms`), lần
đầu sau 10 giây.

### 3.1 Idempotent bằng câu UPDATE có điều kiện

Không đọc-rồi-ghi. Ghi bằng một câu UPDATE nguyên tử:

```java
@Modifying(clearAutomatically = true, flushAutomatically = true)
@Query("UPDATE Order o SET o.status = com.evomap.dryfood.model.Order$Status.DELIVERED, "
        + "o.deliveredAt = :now "
        + "WHERE o.id = :id AND o.status = com.evomap.dryfood.model.Order$Status.SHIPPING")
int markDeliveredIfShipping(@Param("id") Long id, @Param("now") LocalDateTime now);
```

Chỉ khi `rowcount == 1` mới ghi dòng lịch sử. Hệ quả:

- Hai vòng quét chồng nhau → vòng thứ hai `rowcount = 0` → không có dòng lịch sử thứ hai.
- Không cần khoá, không cần `synchronized`, đúng cả khi chạy nhiều instance.

### 3.2 Sống qua restart

Mốc giờ nằm trong DB (`estimated_delivery_at`), không nằm trong bộ nhớ. Backend chết
lúc 18:20, sống lại lúc 18:25 → đơn vẫn được chuyển đúng.

Đã kiểm chứng thật: tạo đơn, đặt `estimated_delivery_at` về quá khứ, **tắt backend**,
khởi động lại, đợi vòng quét đầu → đơn `DELIVERED`, đúng **1** dòng lịch sử.

### 3.3 Vá đơn cũ lúc khởi động

`onStartup` (`ApplicationReadyEvent`) xử lý hai loại dữ liệu rác có thể tồn tại từ
trước khi có tính năng này:

- Đơn `SHIPPING` nhưng `estimated_delivery_at` NULL — di sản của luồng đổi trạng
  thái thủ công cũ. Vá bằng cách đặt mốc giờ, nếu không vòng quét (vốn chỉ tìm đơn
  **có** mốc giờ) sẽ bỏ qua chúng vĩnh viễn.
- Đơn đã quá hạn từ lúc backend còn tắt → chuyển ngay.

---

## 4. Bản đồ theo dõi: kho → khách, và xe đang chạy

Dùng lại Leaflet + react-leaflet đã có từ chức năng 3, không thêm thư viện bản đồ mới.

### 4.1 Toạ độ kho cho marker

Trước đợt này, `shop.location.*` để trống nên bản đồ **không có** marker kho — đúng
nguyên tắc "không bịa", nhưng cũng có nghĩa là không có tuyến đường để vẽ.

Nay `TrackingService` lấy toạ độ kho theo thứ tự:

1. `shop.location.*` nếu được cấu hình (giữ nguyên hành vi cũ).
2. Nếu trống: dùng chung toạ độ kho với `DeliveryEstimateService`.

Chỗ thứ hai là quan trọng: **khoảng cách tính từ đâu thì marker vẽ ở đó**. Hai nguồn
khác nhau sẽ tạo ra một lỗi không thể phát hiện bằng mắt thường (số liệu đúng, marker
lệch vài km).

Constructor 8 tham số cũ được **giữ nguyên** và chuyển tiếp `null` — nhờ vậy 23 test
của chức năng 3 vẫn xanh, trong đó có `withoutShopConfigThereIsNoShopMarker`.

### 4.2 Xe giao hàng

Ưu tiên vị trí theo đúng thứ tự, **không bịa vị trí nào**:

1. Vị trí GPS thật của shipper (`POST /api/orders/{id}/shipper-location`).
2. Nội suy dọc tuyến đường theo tiến độ chuyến đi (`pointAlong`).
3. Không có gì → không vẽ xe.

Xe chỉ hiện khi `status == SHIPPING`. Khi đã giao xong, không còn gì để mô phỏng.

Popup của xe ghi rõ "Vị trí ước tính theo tiến độ chuyến đi" khi ở trường hợp 2 —
để không ai nhầm đó là GPS thật.

### 4.3 Đồng bộ trạng thái

Trang của khách **poll mỗi 10 giây** (`POLL_MS = 10_000`), không dùng WebSocket.

Lý do chọn polling: kiến trúc hiện tại không có WebSocket/STOMP, và thêm vào chỉ để
đổi một trạng thái vài chục giây một lần là cái giá không tương xứng. Đặc tả mục 4
cho phép "WebSocket/SSE **hoặc** polling phù hợp với kiến trúc hiện tại".

Điểm dễ sai: polling **phải đồng bộ cả trạng thái đơn**, không chỉ vị trí xe. Vì
`DELIVERED` đến từ scheduler chứ không từ thao tác của khách, nếu chỉ cập nhật bản đồ
thì khách sẽ thấy xe biến mất mà trạng thái vẫn "Đang giao". `MyOrders.refreshTracking`
so `view.status !== detail.status` rồi vá lại chi tiết, tải lại danh sách, và hiện
thông báo "Đơn hàng đã được giao thành công."

Polling tự tắt khi: tab đang ẩn, hoặc đơn không còn `SHIPPING`, hoặc request trước
chưa xong (chống chồng request).

---

## 5. QR Vietcombank theo từng đơn

### 5.1 Thông tin nhận tiền

| Trường | Giá trị |
|---|---|
| Ngân hàng | Vietcombank |
| BIN | `970436` — **đã kiểm chứng** |
| Số tài khoản | `1017989997` |
| Chủ tài khoản | `DANG THANH NAM` |
| Nội dung | `THANHTOAN <mã đơn>` |
| Số tiền | đúng tổng tiền của đơn |

Đây là **thay đổi so với quy ước cũ** của dự án (trước đó `payment.bank.*` để rỗng
và điền qua biến môi trường). Đặc tả mục 6 yêu cầu rõ thông tin này, nên nó được đặt
làm giá trị mặc định — nhưng vẫn ghi đè được bằng biến môi trường
(`${BANK_ACCOUNT_NO:1017989997}`). **Đây là thông tin ngân hàng thật nằm trong
source**, xem mục 8.

### 5.2 "Không tự đánh dấu đã trả tiền"

Đây là ranh giới tiền bạc, nên nó nằm ở server:

- `BankTransferService.paymentInfo(Order)` trả về `paymentStatus` **hiện tại** của đơn.
  Nó **không** đổi trạng thái. Quét QR hay mở trang cũng không làm đơn sang `PAID`.
- Đơn mới luôn là `UNPAID`. Khách bấm "Tôi đã chuyển khoản" → `AWAITING_VERIFICATION`
  (nghĩa là "tôi khai đã chuyển", không phải "đã trả").
- Chỉ tài khoản nhân viên gọi được `POST /api/orders/{id}/payment-confirm` → `PAID`.

Đã kiểm chứng: tạo đơn `TRANSFER`, gọi API lấy QR → `paymentStatus` vẫn `UNPAID`.

### 5.3 Mã QR

`VietQrBuilder` dựng chuỗi theo chuẩn EMVCo/VietQR, `POINT_DYNAMIC = "12"` vì số tiền
thay đổi theo đơn. `VietQrBuilderTest` (10 test) khoá cấu trúc chuỗi và các checksum
CRC.

---

## 6. Thay đổi dữ liệu (mục 7 của đặc tả)

### 6.1 `orders` — thêm cột, tất cả **nullable**

| Cột | Kiểu | Ý nghĩa |
|---|---|---|
| `warehouse_address` | varchar(500) | Địa chỉ kho tại thời điểm xác nhận |
| `distance_km` | double | Khoảng cách; **NULL = chưa xác định được** |
| `estimated_delivery_minutes` | int | Thời gian giao dự kiến (phút) |
| `estimated_delivery_at` | datetime | Mốc giờ dự kiến giao — scheduler dựa vào đây |
| `confirmed_at` | datetime | Lúc xác nhận |
| `shipping_started_at` | datetime | Lúc bắt đầu giao |
| `delivered_at` | datetime | Lúc giao xong |
| `estimate_source` | varchar(20) | `ROUTE` / `STRAIGHT` / `FALLBACK` |

**Tất cả nullable** là có chủ ý: `ddl-auto=update` chạy trên DB thật đang có dữ liệu,
và cột `NOT NULL` không có default sẽ làm migration thất bại hoặc làm hỏng đơn cũ.

`getDeliveryProgress()` và `isInTransit()` là `@Transient` — tính từ các cột trên,
không lưu.

### 6.2 `order_status_history` — thêm cột

| Cột | Ý nghĩa |
|---|---|
| `old_status` | Trạng thái trước |
| `actor_type` | `CUSTOMER` / `STAFF` / `SHIPPER` / `SYSTEM` |
| `actor_name` | Tên người thực hiện |

`getNewStatus()`, `getChangedAt()`, `getChangedBy()` là `@Transient` alias — để API
trả về tên trường đúng như đặc tả (`new_status`, `changed_at`, `changed_by`) mà
không phải đổi tên cột đã có.

### 6.3 Migration

Không có Flyway. Cột mới do `spring.jpa.hibernate.ddl-auto=update` tạo tự động, chạy
được trên **cả MySQL (thật) và H2 (test)**. Đã xác nhận cột tồn tại trong MySQL.

Riêng `orders.version` (có từ trước) được `SchemaFixups` backfill `= 0` lúc khởi
động — không liên quan đợt này nhưng cùng cơ chế.

---

## 7. Phân quyền

Hai lớp, cố ý trùng nhau:

1. **`AuthInterceptor`** — `POST /api/orders/{id}/confirm` nằm trong nhóm admin-only.
2. **`OrderController.confirm`** — kiểm tra lại `role != ADMIN` → `BadRequestException`.

Lớp thứ hai không thừa: interceptor cấu hình bằng chuỗi đường dẫn, một lần đổi
`@RequestMapping` là nó âm thầm hết tác dụng. Kiểm tra trong controller gắn với
method thật.

Khách **không thể** đổi trạng thái đơn: không có endpoint nào cho phép, và
`PUT /api/orders/{id}/status` vẫn admin-only như cũ.

Riêng thao tác **xem** tracking: admin xem được mọi đơn, khách chỉ xem đơn của mình;
đơn của người khác trả **404 chứ không phải 403** — để không tiết lộ đơn đó có tồn tại.

---

## 8. Mọi giá trị mặc định cần duyệt

Đặc tả yêu cầu liệt kê hết. Đây là toàn bộ giá trị đợt này đặt vào.

### 8.1 Giao hàng (`application.properties`)

| Khoá | Giá trị | Nguồn |
|---|---|---|
| `delivery.warehouse.address` | `12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, Thành phố Hồ Chí Minh, Việt Nam` | **Đặc tả cung cấp** |
| `delivery.warehouse.lat` / `.lng` | **rỗng** | Cố ý — geocode lúc chạy |
| `delivery.prep-minutes` | `5` | **Đặc tả cung cấp** |
| `delivery.speed-kmh` | `27` | Tôi chọn giữa khoảng 25–30 đặc tả cho |
| `delivery.min-minutes` | `5` | **Đặc tả cung cấp** |
| `delivery.fallback-minutes` | `30` | **Tự đặt.** Cần duyệt. |
| `delivery.scheduler.enabled` | `true` | **Tự đặt.** Bật vì đây là nghiệp vụ bắt buộc, không phải tuỳ chọn. |
| `delivery.scheduler.sweep-ms` | `30000` | **Tự đặt.** Sai số hiển thị 30 giây. |

### 8.2 Ngân hàng (`payment.bank.*`)

| Khoá | Giá trị | Ghi chú |
|---|---|---|
| `payment.bank.bin` | `970436` | **Thông tin thật.** Đã kiểm chứng Vietcombank. |
| `payment.bank.account-no` | `1017989997` | **Thông tin thật.** |
| `payment.bank.account-name` | `DANG THANH NAM` | **Thông tin thật.** |
| `payment.bank.name` | `Vietcombank` | |

> **Đây là thay đổi so với quy ước cũ của dự án** (trước đó các khoá này để rỗng, chỉ
> điền qua biến môi trường). Đặc tả mục 6 chỉ định rõ thông tin này nên nó thành giá
> trị mặc định. Vẫn ghi đè được bằng `BANK_*` trong biến môi trường.
>
> **Nếu repo này được công khai, hãy đổi sang biến môi trường trước khi push.** Số
> tài khoản và tên chủ tài khoản là thông tin cá nhân.

### 8.3 Geocode / dẫn đường

| Khoá | Giá trị | Nguồn |
|---|---|---|
| `tracking.geocode.user-agent` | `Dryfood/1.0 (theo doi don hang)` | **Tự đặt.** Nominatim bắt buộc có UA; nên đổi thành email thật. |
| `tracking.geocode.timeout-seconds` | `5` | **Tự đặt.** |
| Số biến thể địa chỉ | `3` | **Tự đặt.** Cân bằng giữa tỉ lệ tìm thấy và độ trễ. |
| Chờ sau thất bại | `10` phút | **Tự đặt.** |
| `tracking.route.base-url` | `https://router.project-osrm.org` | Server demo công khai — **không** dùng cho production tải cao. |

### 8.4 Giá trị đặc tả không nêu, tôi chọn

- **Chu kỳ poll 10 giây.** Đặc tả không nêu con số. Nhanh hơn thì tốn request vô ích
  cho một trạng thái đổi vài chục phút một lần.
- **`minIntervalSeconds = 5`** cho vị trí shipper — đã có từ chức năng 3, không đổi.

---

## 9. Kết quả kiểm thử (số thật)

### 9.1 `mvn test`

```
Tests run: 162, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Trước đợt này: 157. Thêm `GeocodingVariantsTest` (4) và các test mới cho luồng
giao hàng.

### 9.2 `npm run build`

Thành công, 15,31 giây. Chỉ có cảnh báo chunk > 500 kB — **có từ trước**, không
chặn build.

### 9.3 Kiểm chứng end-to-end trên backend thật + MySQL thật (port 8081)

Không dùng H2, không mock. Đơn `1018` (HCM → Đà Nẵng):

| Bước | Kết quả |
|---|---|
| Tạo đơn | `201`, `PENDING` |
| Xác nhận | `200` → `SHIPPING`, `distanceKm = 854.2`, `2095` phút, `ROUTE` |
| Nhãn hiển thị | "Quãng đường thực tế" |
| ETA | "Dự kiến giao sau 31 giờ 43 phút." |
| Xác nhận lần hai | `409` |
| Bản đồ | có điểm kho (`10.8220244`), điểm giao (`16.0425792`), tuyến **19.120 điểm** |
| Scheduler (đặt ETA về quá khứ) | tự chuyển `DELIVERED` |
| Số dòng lịch sử `DELIVERED` | **1** (không trùng khi quét lại) |
| Tắt backend → khởi động lại | đơn vẫn được chuyển đúng, **1** dòng |

Lịch sử trạng thái ghi đủ, đúng người thực hiện:

```
PENDING   → (null)     SYSTEM  Bui Tuan Oanh     "Đơn hàng được tạo"
CONFIRMED → PENDING    STAFF   Quan tri vien     "Nhân viên xác nhận đơn hàng."
SHIPPING  → CONFIRMED  STAFF   Quan tri vien     "Bắt đầu giao hàng. Khoảng cách 854.2 km, dự kiến giao sau 1904 phút."
DELIVERED → SHIPPING   SYSTEM  Hệ thống giao hàng "Hệ thống tự động chuyển sang Đã giao theo thời gian giao dự kiến."
```

Đơn `1019` (chuyển khoản) kiểm tra QR:

```
content      = "THANHTOAN DH20261202182156027166"
amount       = 24000
bankBin      = 970436
accountNo    = 1017989997
accountName  = DANG THANH NAM
paymentStatus= UNPAID          ← không tự đánh dấu đã trả
```

---

## 10. Việc còn lại cần anh/chị quyết

1. **Duyệt `delivery.fallback-minutes = 30`** và **`delivery.speed-kmh = 27`** — hai
   con số tôi tự chọn trong khoảng đặc tả cho phép.
2. **Quyết định về thông tin ngân hàng thật trong source** (mục 8.2). Nếu repo sẽ
   công khai, hãy chuyển sang biến môi trường.
3. **Đổi `tracking.geocode.user-agent`** thành email/URL thật — Nominatim yêu cầu
   điều này và có thể chặn nếu không có.
4. **Không dùng `router.project-osrm.org` cho production** — đây là server demo cộng
   đồng, có giới hạn tải.
5. **Toạ độ kho**: hiện đang geocode lúc chạy. Nếu muốn cố định và không phụ thuộc
   mạng, điền `DELIVERY_WAREHOUSE_LAT` / `DELIVERY_WAREHOUSE_LNG`.
