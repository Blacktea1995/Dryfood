# Chức năng 3 — Theo dõi đơn hàng trên bản đồ

## Mục tiêu

Khách xem được hành trình đơn hàng giống Shopee: dòng thời gian trạng thái, và một
bản đồ hiển thị kho lấy hàng, điểm giao, vị trí người giao hàng cùng tuyến đường.

Nguyên tắc bao trùm cả chức năng: **không bịa dữ liệu địa lý**. Thiếu toạ độ kho,
chưa xác định được địa chỉ giao, hay shipper chưa gửi vị trí thì bản đồ không vẽ
điểm đó, và giao diện nói rõ *vì sao* thiếu bằng một dòng chú thích. Một marker bịa
ra còn tệ hơn không có marker, vì khách sẽ tin vào toạ độ sai.

## Thay đổi phía backend

### Cấu hình

`backend/src/main/resources/application.properties`:

```properties
# Toạ độ kho/cửa hàng. Bỏ trống = không có marker kho, không vẽ được tuyến.
shop.location.lat=${SHOP_LAT:}
shop.location.lng=${SHOP_LNG:}
shop.location.name=${SHOP_NAME:Cửa hàng Dryfood}

# Geocode địa chỉ giao hàng một lần khi tạo đơn, qua Nominatim (OpenStreetMap).
tracking.geocode.enabled=${TRACKING_GEOCODE_ENABLED:true}
tracking.geocode.user-agent=${TRACKING_GEOCODE_UA:Dryfood/1.0 (theo doi don hang)}
tracking.geocode.email=${TRACKING_GEOCODE_EMAIL:}
tracking.geocode.timeout-seconds=5

# Định tuyến OSRM. Lỗi mạng thì dự phòng đường thẳng, không báo lỗi cho khách.
tracking.route.enabled=${TRACKING_ROUTE_ENABLED:true}
tracking.route.base-url=${TRACKING_ROUTE_URL:https://router.project-osrm.org}
tracking.route.timeout-seconds=4
tracking.route.cache-seconds=600

# Chế độ mô phỏng, CHỈ để trình diễn khoá luận. Mặc định TẮT.
tracking.simulation.enabled=${TRACKING_SIMULATION_ENABLED:false}

# Vị trí shipper: tối thiểu bao nhiêu giây giữa hai lần gửi (chống spam).
tracking.location.min-interval-seconds=5
```

`shop.location.lat/lng` **cố ý không có giá trị mặc định**. Đó là vị trí thật của
cửa hàng; đoán một con số rồi hiển thị như thật là vi phạm nguyên tắc trên. Chưa
điền thì bản đồ chỉ có dòng thời gian.

### Bảng mới `shipper_locations`

Một dòng cho mỗi đơn (`uk_shipper_location_order`), giữ vị trí **mới nhất** — không
lưu lịch sử di chuyển từng bước. Lý do: yêu cầu chỉ cần "vị trí hiện tại của
shipper", còn lịch sử điểm danh GPS đầy đủ là bài toán khác (và nặng hơn nhiều về
dung lượng lẫn quyền riêng tư).

| Cột | Kiểu | Ghi chú |
|---|---|---|
| `id` | bigint PK | |
| `order_id` | bigint, unique | `@OneToOne` lazy tới `orders` |
| `lat`, `lng` | double | WGS84 |
| `shipper_name` | varchar(120) | tuỳ chọn |
| `shipper_phone` | varchar(40) | tuỳ chọn |
| `updated_at` | datetime | dùng để tính "cập nhật 3 phút trước" |

Lưu ý: `shipper-location` ghi bằng *upsert* — đơn đã có dòng thì cập nhật, chưa có
thì tạo. Không có ràng buộc "chỉ một dòng" nào bị vi phạm khi gọi nhiều lần.

### Ba service

**`GeocodingService`** — đổi địa chỉ giao hàng thành toạ độ qua Nominatim.

- Chỉ gọi khi `tracking.geocode.enabled=true` **và** có User-Agent. Nominatim từ
  chối (và có thể chặn IP) nếu thiếu User-Agent nhận diện ứng dụng, nên thiếu UA
  được coi là *tắt*, không phải lỗi.
- Giới hạn 1100 ms giữa hai lần gọi (chính sách 1 req/s của Nominatim).
- Dùng `java.net.http.HttpClient` của JDK — không thêm thư viện ngoài.
- **Không bao giờ ném exception.** Geocode là việc phụ; địa chỉ Việt Nam geocode
  kém, nên thất bại là chuyện bình thường và không được làm hỏng việc tạo đơn.

**`RouteService`** — lấy tuyến đường qua OSRM.

- Trả `Route(points, distanceMeters, durationSeconds, source)`.
- `source = "OSRM"` là đường thật; `source = "STRAIGHT"` là **dự phòng đường
  thẳng** khi OSRM lỗi/hết giờ. Giao diện vẽ nét đứt và ghi "Ước tính theo đường
  thẳng" cho trường hợp này, để khách không tưởng đó là con đường thật.
- Tuyến dự phòng được cache ~60 giây; tuyến thật cache theo
  `tracking.route.cache-seconds` để không gọi OSRM mỗi lần khách mở đơn.
- `haversineMeters(...)` là static để test được mà không cần mạng.

**`TrackingService`** — lắp ráp câu trả lời.

Trả record `TrackingView`:

```
orderId, orderCode, status, statusLabel,
timeline[],                       // dòng thời gian từ OrderStatusHistory
shop{kind,label,lat,lng,note},    // null nếu chưa cấu hình toạ độ
delivery{kind,label,lat,lng,note},// null nếu chưa xác định được
shipper{kind,label,lat,lng,note}, // null nếu chưa có / không được phép xem
route{points,distanceMeters,durationSeconds,source},
simulation: boolean,              // true = dữ liệu mô phỏng
shipperLocationAge: String,       // "vừa xong" / "3 phút trước" / ...
notices[]                         // vì sao thiếu điểm nào
```

`notices[]` chính là chỗ thực thi nguyên tắc không bịa dữ liệu, ví dụ:

- `"Chưa cấu hình toạ độ kho nên bản đồ chưa hiện điểm lấy hàng."`
- `"Người giao hàng chưa gửi vị trí nên bản đồ chưa có điểm đang giao."`
- `"Chưa xác định được toạ độ địa chỉ giao hàng nên bản đồ chưa hiện điểm giao."`
- `"Đơn đã hủy nên không hiển thị bản đồ giao hàng."`

### Endpoint

| Method | Path | Quyền | Việc |
|---|---|---|---|
| GET | `/api/orders/{id}/tracking` | chủ đơn | Xem hành trình |
| POST | `/api/orders/{id}/delivery-point` | chủ đơn | Khách tự ghim toạ độ giao |
| POST | `/api/orders/{id}/shipper-location` | admin | Shipper/nhân viên gửi vị trí |
| POST | `/api/orders/{id}/simulate-shipper` | admin | Đẩy vị trí giả (chỉ khi bật mô phỏng) |

Vì sao dùng `POST` cho `delivery-point` và `shipper-location`: `AuthInterceptor`
đang chặn `PUT` trên `/api/orders/**` với khách (để khách không tự đổi trạng thái
đơn). Thêm `PUT` sẽ phải nới lỏng một quy tắc đang đúng; `POST` giữ nguyên quy tắc
đó và vẫn đúng ngữ nghĩa "gửi một sự kiện".

### Quyền riêng tư

Đây là phần dễ làm sai nhất, nên kiểm chứng bằng script thật:

| Tình huống | Kết quả thực tế |
|---|---|
| Chủ đơn, đơn đang giao | **200** — có `shipper`, `route.source = OSRM` |
| Khách khác xem đơn người ta | **404** `Không tìm thấy đơn hàng id=149` |
| Không đăng nhập | **401** `Vui long dang nhap (thieu token)` |
| Đơn không tồn tại | **404** |
| Chủ đơn, đơn đã giao | **200**, `shipper = null`, `route = null` |
| Khách tự gửi vị trí shipper | **401** `Khong co quyen truy cap (can tai khoan admin)` |

Trả **404** chứ không phải 403 cho đơn của người khác là cố ý: 403 sẽ xác nhận
"mã đơn này có tồn tại", tức là rò rỉ thông tin. 404 không nói gì.

Giao xong hoặc huỷ thì `shipper` và `route` ngừng được trả — vị trí shipper chỉ có
ý nghĩa khi đơn đang trên đường.

### Chế độ mô phỏng

`tracking.simulation.enabled=false` mặc định. Khi tắt, `simulate-shipper` trả 400
`"Chế độ mô phỏng đang tắt."` Khi bật, mọi câu trả lời mang `simulation = true` và
giao diện gắn nhãn đỏ **"Vị trí mô phỏng — không phải GPS thật"** đè lên bản đồ.
Đây là ràng buộc của đề bài: dữ liệu giả không bao giờ được trông giống GPS thật.

## Thay đổi phía frontend

### `store/OrderTracking.jsx` — dòng thời gian

Vẽ từ `tracking.timeline` của server, **không** tự suy ra từ `status`. Chỉ server
mới biết mốc thời gian thật của từng bước (đơn cũ có thể thiếu lịch sử), và hai
nguồn sự thật cho cùng một dòng thời gian là cách chắc chắn nhất để chúng lệch nhau.

Mỗi bước: `label`, `description`, `actorName` (`ACTOR_LABEL` đổi mã thành chữ),
`at` → `HH:mm · dd/mm/yyyy`, cộng `done`/`current` để tô màu. Có skeleton khi đang
tải và trạng thái lỗi riêng.

### `store/TrackingMap.jsx` — bản đồ Leaflet

- `leaflet@1.9.4` + `react-leaflet@4.2.1` (hai thư viện được phép theo ràng buộc).
- Marker dựng bằng `L.divIcon` + HTML inline: Vite không tự copy file ảnh của
  Leaflet sang `dist`, nên dùng ảnh mặc định sẽ ra marker vỡ trên bản build.
- **Kho (K)** xanh đậm · **Điểm giao (G)** vàng · **Shipper (S)** đỏ.
- `FitBounds` gọi `invalidateSize()` sau 60 ms. Leaflet tự đo khung; trong modal
  vừa mở khung còn 0 px nên nó đo ra 0 và hiện ô xám. Đây là lỗi rất dễ gặp và rất
  khó đoán nếu không biết.
- Tuyến: nét liền màu xanh khi `source = OSRM`, nét đứt màu nâu khi `STRAIGHT`.
- `hasMap` tính ở client: `tracking.shop || tracking.delivery || tracking.shipper`.
  Không thêm trường này vào JSON vì Jackson không serialize method `hasMap()` của
  record — thêm vào sẽ là một trường chết.
- Nhãn "Cập nhật lúc …" đặt **góc trên-phải**: góc dưới-phải là chỗ Leaflet gắn
  dòng bản quyền OpenStreetMap, để chung một góc thì hai thứ đè lên nhau (đã thấy
  đúng như vậy khi chạy thử, và đã sửa).
- Khách bấm "Chọn vị trí giao hàng trên bản đồ" → bấm lên bản đồ → "Lưu vị trí" để
  tự ghim toạ độ, dùng khi geocode không tìm ra địa chỉ.

### `store/MyOrders.jsx`

Modal chi tiết đơn gọi `api.getOrderTracking(id)` khi mở. Nút "Hủy đơn" và
`CancelOrderModal` của chức năng 1 vẫn hoạt động như cũ. Đã bỏ state `timeline` và
lời gọi `api.getOrderTimeline` cũ, vì dòng thời gian nay lấy từ `tracking.timeline`
— giữ cả hai là hai nguồn sự thật.

## Sự cố thật đã gặp và cách sửa

### 1. `500 Could not commit JPA transaction` khi lưu điểm giao

Triệu chứng: mọi thao tác ghi trên **đơn cũ** trả 500, đơn mới thì bình thường.

Nguyên nhân gốc: `orders.version` (khoá lạc quan thêm ở chức năng 4) là `NULL` trên
các dòng có từ trước, vì `ddl-auto=update` thêm cột với `DEFAULT NULL`. Hibernate
sinh `UPDATE ... WHERE id=? AND version=?`; so sánh với `NULL` không bao giờ khớp,
0 dòng bị cập nhật, Hibernate coi là xung đột và rollback cả transaction.

`GlobalExceptionHandler` nuốt mất nguyên nhân (chỉ trả `ex.getMessage()`), nên phải
soi thẳng MySQL mới thấy.

Cách sửa: `config/SchemaFixups.java` — một `ApplicationRunner` chạy
`UPDATE orders SET version = 0 WHERE version IS NULL`, idempotent, bọc try/catch để
lỗi ở bước này không làm sập khởi động.

Vì sao không bỏ `@Version`: khoá lạc quan của chức năng 4 vẫn cần cho luồng đối soát
thanh toán. Vá dữ liệu một lần rẻ hơn nhiều so với mất tính năng đó. Fixup chạy được
trên cả H2 và MySQL, và trên dòng đã có `version` thì không đụng tới.

`SchemaFixupsTest` khoá lại đúng hành vi này: chỉ backfill `NULL`, giữ nguyên giá
trị đã có, và chạy lại lần hai không đổi gì.

### 2. `findExpiredUnpaidTransfers` (từ chức năng 4, phát hiện khi test F3)

JPQL nhúng literal enum lồng nhau không chạy được. Đã sửa bằng cách truyền
`PaymentStatus` qua `@Param`. `OrderPaymentQueryTest` chạy JPQL thật trên H2 để
không tái diễn.

## Kiểm thử

`mvn test`: **132 test, 0 lỗi**. Trong đó `TrackingServiceTest` (23 test) phủ:

- Đơn chưa có toạ độ kho → `shop = null` **và** có `notices` giải thích.
- Chưa có vị trí shipper → `shipper = null`, có notice.
- Đơn đã giao / đã huỷ → không trả `shipper`, không trả `route`.
- `source = STRAIGHT` khi OSRM tắt, `distanceMeters` khác `null`.
- `simulation` phản ánh đúng cờ cấu hình.
- `haversineMeters` đúng trên các cặp điểm đã biết.

Test **không gọi mạng ra ngoài**: `application-test.properties` đặt
`tracking.geocode.enabled=false` và `tracking.route.enabled=false`. Bộ test không
phụ thuộc Internet và không bị Nominatim chặn IP.

`npm run build`: **thành công**. Bundle `1.173,69 kB` (gzip `328,51 kB`) — vượt
ngưỡng cảnh báo 500 kB của Vite. Đây là cảnh báo có từ trước, không phải lỗi, và
không chặn build. Leaflet thêm vào khoảng 150 kB.

### Kiểm chứng thủ công trên trình duyệt

- Đăng nhập `khach2@dryfood.vn`, mở `/store/orders`, bấm "Chi tiết" đơn đang giao.
- Dòng thời gian hiện 4 bước đúng mốc giờ, bước hiện tại được tô đậm.
- Bản đồ hiện tuyến OSRM nét liền, marker **G** (điểm giao) và **S** (shipper),
  dòng "1.4 km còn lại · khoảng 2 phút nữa".
- Không có marker kho, kèm dòng chú thích đúng lý do (chưa cấu hình toạ độ kho).
- Console **không có lỗi**.
- Chế độ mobile (375 px): modal thành bottom sheet, bản đồ co đúng bề rộng, không
  tràn ngang (`document.scrollWidth = 375`).

## Điều chưa làm (và vì sao)

- **Tra cứu theo mã đơn khi không đăng nhập.** Đề bài cho phép dạng này nhưng chỉ
  được trả dòng thời gian, không trả vị trí shipper. Dự án **chưa có** endpoint tra
  cứu đơn bằng mã, nên không có gì để mở rộng — làm mới sẽ là thêm cả một luồng
  tra cứu, ngoài phạm vi "chỉ làm các chức năng theo yêu cầu".
- **Lịch sử di chuyển của shipper.** Chỉ lưu vị trí mới nhất, xem lý do ở phần bảng.
- **Vị trí GPS thật từ app shipper.** Chưa có app shipper; endpoint
  `shipper-location` để dành cho app đó hoặc cho nhân viên nhập tay.
- **Nút chat nổi che modal trên mobile.** Hai nút nổi (liên hệ nhanh `z-[55]`, trợ lý
  `z-[60]`) đang cao hơn modal (`z-50`) nên che góc dưới-phải của mọi modal, không
  riêng modal này. Lỗi có từ trước chức năng 3 (`ProductDetail.jsx` đã phải dùng
  `z-[70]` để né). Không sửa trong lần này vì nằm ngoài phạm vi và sẽ đổi giao diện
  toàn site; ghi lại để anh xử lý riêng nếu muốn.
