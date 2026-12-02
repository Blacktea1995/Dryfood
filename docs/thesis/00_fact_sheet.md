# 00 — FACT SHEET KHẢO SÁT MÃ NGUỒN DRYFOOD

> **Mục đích:** ghi lại **chỉ những gì thực sự có trong mã nguồn** tại thời điểm khảo sát, làm nguồn sự thật duy nhất (single source of truth) cho các chương 1–4. Mọi nội dung trong báo cáo khóa luận phải truy vết được về một mục trong tài liệu này.
>
> **Phạm vi khảo sát:** `backend/` (toàn bộ `src/main/java`, `src/test/java`, `pom.xml`, `application.properties`, `Dockerfile`) và `frontend/` (toàn bộ `src`, `package.json`, `vite.config.js`, `vercel.json`, `index.html`), cùng các tệp ở gốc repo (`render.yaml`, `DEPLOY.md`, `DESIGN.md`, `PRODUCT.md`).
>
> **Nguyên tắc:** không suy diễn. Chỗ nào mã nguồn không có thì ghi rõ "không có" và đưa vào mục 15 `[CẦN XÁC NHẬN]`.

---

## 1. Thông tin chung về kho mã

| Hạng mục | Giá trị (đọc từ repo) |
|---|---|
| Đường dẫn gốc | `C:\Users\Admin\Downloads\Dry_food\Dryfood` |
| Tên đề tài trong mã | `Dryfood` / `DryFood` |
| Số commit trên nhánh hiện tại | 25 |
| Commit đầu tiên | `5648efa` — "first" — 2026-09-30 |
| Commit gần nhất | `a96d5b4` — "chore(ui): replace placeholder contacts with real contact info" — 2026-11-23 |
| Nhánh | `main` (nhánh duy nhất được khảo sát) |
| Cấu trúc cấp 1 | `backend/`, `frontend/`, `data/`, `agent/`, `skills/`, `docs/`, các thư mục cấu hình công cụ AI (`.adal`, `.claude`, `.codex`, …) |

**Ghi chú:** các thư mục `.adal`, `.claude`, `.codex`, `.agents`, `agent/`, `skills/` là cấu hình công cụ hỗ trợ lập trình bằng AI, **không thuộc phạm vi đồ án** và không được mô tả trong báo cáo.

**Lịch sử commit (đầy đủ, theo thứ tự thời gian ngược):**
```
a96d5b4 chore(ui): replace placeholder contacts with real contact info
40a3344 fix(ui): responsive storefront/admin
b90e6ae feat(ui): footer info modals
0461a3b refactor(ui): restructure storefront home layout
d9cc429 ui(storefront): nâng cấp storefront cao cấp...
023d656 update AI
44a3289 feat(analytics): AI insigh...
3c54093 2nd
94750b2 edit
22b0509 Create vercel.json
a0d49fd Add Render deployment (Dockerfile + render.yaml), make port env-driven
5648efa first
(+ 13 commit trước đó, xem `git log`)
```

---

## 2. Công nghệ và phiên bản (chỉ những gì có trong `pom.xml` / `package.json`)

### 2.1 Backend — `backend/pom.xml`

| Thành phần | Phiên bản / giá trị | Khai báo ở đâu |
|---|---|---|
| Java | **21** | `<java.version>21</java.version>` |
| Spring Boot | **3.5.3** | `spring-boot-starter-parent` |
| `groupId` / `artifactId` / `version` | `com.evomap` / `dryfood` / `1.0.0` | toạ độ Maven |
| `spring-boot-starter-web` | theo parent 3.5.3 | dependency |
| `spring-boot-starter-data-jpa` | theo parent | dependency |
| `spring-boot-starter-validation` | theo parent | dependency |
| `mysql-connector-j` | theo parent | dependency |
| `spring-boot-devtools` | theo parent | dependency |
| `spring-boot-starter-test` | theo parent | dependency (scope test) |
| `spring-boot-maven-plugin` | theo parent | build plugin |

**KHÔNG có trong `pom.xml`:** `spring-boot-starter-security`, bất kỳ thư viện JWT nào (`jjwt`, `nimbus-jose-jwt`, `java-jwt`), `spring-boot-starter-thymeleaf`, `springdoc-openapi`, `lombok`, `h2`, `flyway`, `liquibase`, lettuce/redis, thư viện gọi HTTP bên thứ ba (dùng `java.net.http.HttpClient` của JDK).

> **Hệ quả cho Chương 2:** mục "xác thực và phân quyền (JWT/Spring Security nếu có)" của bố cục **phải viết theo cơ chế tự cài đặt** (opaque token + `HandlerInterceptor` + PBKDF2), **không được** trình bày JWT hay Spring Security như đã dùng. Xem mục 6.

### 2.2 Cơ sở dữ liệu

| Hạng mục | Giá trị | Nguồn |
|---|---|---|
| Hệ quản trị | **MySQL** | `application.properties` |
| Driver | `com.mysql.cj.jdbc.Driver` | `application.properties` |
| Dialect | `org.hibernate.dialect.MySQLDialect` | `application.properties` |
| CSDL mặc định | `dryfood` | `application.properties` |
| Host:port mặc định | `127.0.0.1:3306` | `application.properties` |
| Tham số URL | `useUnicode=true`, `characterEncoding=utf8`, `serverTimezone=Asia/Ho_Chi_Minh`, `createDatabaseIfNotExist=true`, `sslMode=DISABLED` | `application.properties` |
| Tài khoản mặc định | user `dryfood`, mật khẩu `Dryfood@2026` (đều ghi đè được bằng biến môi trường) | `application.properties` |
| Quản lý schema | `spring.jpa.hibernate.ddl-auto=update` (Hibernate tự sinh/cập nhật bảng) | `application.properties` |
| Log SQL | `spring.jpa.show-sql=false`, `format_sql=true`, `org.hibernate.SQL=WARN`, `com.evomap.dryfood=INFO` | `application.properties` |
| Giới hạn upload | `max-file-size=5MB`, `max-request-size=10MB` | `application.properties` |
| Cổng chạy | `${PORT:8080}` | `application.properties` |

**Không có H2.** Tệp `PRODUCT.md` ở gốc repo ghi "In-memory H2 database" — **đây là tài liệu lỗi thời, không khớp mã nguồn**. Xem mục 16.

### 2.3 Frontend — `frontend/package.json`

| Thành phần | Phiên bản | Loại |
|---|---|---|
| React | **18.3.1** | dependency |
| React DOM | 18.3.1 | dependency |
| Vite | **5.4.8** | devDependency |
| `@vitejs/plugin-react` | 4.3.1 | devDependency |
| Tailwind CSS | **4.0.0** | devDependency |
| `@tailwindcss/vite` | 4.0.0 | devDependency |
| `react-router-dom` | 6.26.2 | dependency |
| `recharts` | 3.10.1 | dependency (biểu đồ trang quản trị) |
| `@phosphor-icons/react` | 2.1.10 | dependency (bộ icon) |
| `@fontsource/be-vietnam-pro` | 5.3.0 | dependency (font, self-host) |
| Tên gói / phiên bản | `dryfood-frontend` / `1.0.0` | — |
| Script | `dev` = `vite`, `build` = `vite build`, `preview` = `vite preview` | — |

**KHÔNG có:** TypeScript (toàn bộ là `.jsx`/`.js`), Redux/Zustand (state bằng Context API), Axios (dùng `fetch`), thư viện UI ngoài (Tailwind + component tự viết), test runner frontend (không có Vitest/Jest/Playwright).

### 2.4 Hạ tầng triển khai

| Thành phần | Cấu hình thực tế | Nguồn |
|---|---|---|
| Docker build | stage 1 `maven:3.9-eclipse-temurin-21` → stage 2 `eclipse-temurin:21-jre` | `backend/Dockerfile` |
| Artifact | `dryfood-1.0.0.jar`, `EXPOSE 8080` | `backend/Dockerfile` |
| Render | web service `dryfood-backend`, runtime docker, `rootDir: backend`, `plan: free`, `healthCheckPath: /api/products` | `render.yaml` |
| Vercel | rewrite `/api/:path*` → `https://dryfood-2.onrender.com/api/:path*`; SPA fallback `/(.*)` → `/index.html` | `frontend/vercel.json` |
| Vite dev server | port `5173`, proxy `/api` → `http://localhost:8080` | `frontend/vite.config.js` |
| CSDL trên cloud | Aiven MySQL, cấu hình qua `SPRING_DATASOURCE_URL` / `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD`, `sslMode=REQUIRED` | `DEPLOY.md` |
| Biến môi trường AI | `OPENAI_API_KEY` (tuỳ chọn), `OPENAI_MODEL` (mặc định ghi trong `DEPLOY.md` là `gpt-4o-mini`) | `DEPLOY.md` |
| CORS | `http://localhost:5173`, `http://127.0.0.1:5173` (khai báo trên controller) | mã nguồn controller |

---

## 3. Kiến trúc và cấu trúc thư mục

### 3.1 Kiểu kiến trúc

- **Backend:** ứng dụng nguyên khối (monolith) Spring Boot theo mô hình phân lớp **Controller → Service → Repository → Entity**, REST API trả JSON, xác thực bằng interceptor, không dùng session server-side.
- **Frontend:** ứng dụng một trang (SPA) React, chia hai khu vực độc lập: khu cửa hàng (`/store/*`) và khu quản trị (`/admin/*`), giao tiếp backend qua lớp `api/client.js`.
- **Triển khai:** tách rời frontend (Vercel, tĩnh) và backend (Render, Docker) — mô hình tách frontend/backend (decoupled).

### 3.2 Cây thư mục backend (gói gốc `com.evomap.dryfood`)

```
backend/src/main/java/com/evomap/dryfood/
├── DryfoodApplication.java
├── config/
│   ├── AuthInterceptor.java      (108 dòng)  xác thực + phân quyền
│   ├── DataSeeder.java           (476 dòng)  sinh dữ liệu mẫu
│   └── WebConfig.java                        CORS + đăng ký interceptor
├── controller/
│   ├── AnalyticsController.java  (218)
│   ├── AssistantController.java
│   ├── AuthController.java       (123)
│   ├── CustomerController.java
│   ├── DashboardController.java
│   ├── ExportController.java     (104)
│   ├── OrderController.java      (83)
│   ├── ProductController.java
│   ├── ReviewController.java
│   └── VoucherController.java
├── exception/
│   ├── BadRequestException.java
│   ├── GlobalExceptionHandler.java
│   ├── NotFoundException.java
│   └── UnauthorizedException.java
├── model/
│   ├── AuthToken.java, Customer.java, Order.java (171), OrderItem.java (99),
│   ├── OrderStatusHistory.java (82), Product.java (154), Review.java (103),
│   ├── User.java (140), Voucher.java (210)
│   └── analytics/
│       ├── AnalyticsJob.java, AnalyticsSnapshot.java
│       ├── ChurnRiskCustomer.java, DemandForecast.java, ForecastPoint.java,
│       ├── Recommendation.java, RFM.java, RfmSegment.java
├── repository/
│   ├── AnalyticsJobRepository, AnalyticsSnapshotRepository, AuthTokenRepository,
│   ├── CustomerRepository, OrderRepository (91), OrderStatusHistoryRepository,
│   ├── ProductRepository, ReviewRepository, UserRepository, VoucherRepository
└── service/
    ├── AssistantService.java (297), AuthService.java (204), CustomerService.java,
    ├── DashboardService.java (124), DashboardSummary.java,
    ├── OpenAiChatService.java (111), OrderRequest.java, OrderService.java (238),
    ├── ProductService.java (126), RevenuePoint.java, ReviewService.java (127),
    ├── StatusCount.java, TopProduct.java, VoucherService.java (114)
    └── analytics/
        ├── AnalyticsAiService.java (704)
        ├── AnalyticsDataService.java (130)
        ├── AnalyticsInsightsService.java (181)  ← KHÔNG được inject ở đâu (dead code)
        ├── AnalyticsService.java (340)
        ├── AnalyticsValidator.java (139)
        ├── ForecastEngine.java (161)
        └── RfmRecencyTest-support
```

### 3.3 Cây thư mục frontend (`frontend/src`)

```
frontend/src/
├── main.jsx (13), App.jsx (98)              khai báo route
├── api/client.js (128)                       lớp gọi API duy nhất
├── auth/AuthContext.jsx (107)               context đăng nhập
├── components/                              dùng chung cho admin
│   ├── AiInsightWidget.jsx (161), BarChart.jsx (60), DonutChart.jsx (69),
│   ├── KpiCard.jsx (55), Layout.jsx (140), Modal.jsx (24),
│   ├── RequireAuth.jsx (34), StatCard.jsx (42), StatusBadge.jsx (28)
├── pages/                                   khu quản trị
│   ├── Analytics.jsx (506), Customers.jsx (215), Dashboard.jsx (156),
│   ├── Login.jsx (130), Orders.jsx (509), Products.jsx (373),
│   ├── Register.jsx (148), Vouchers.jsx (259)
├── store/                                   khu cửa hàng
│   ├── StoreHome.jsx (284), StoreLayout.jsx (538), ProductDetail.jsx (325),
│   ├── CartContext.jsx (93), CartDrawer.jsx (159), Checkout.jsx (253),
│   ├── MyOrders.jsx (222), Profile.jsx (108), AssistantChat.jsx (181),
│   ├── InfoModal.jsx (268), Ui.jsx (368),
│   ├── categories.js (49), productImages.js (74), siteConfig.js (112),
│   ├── footerContent.js (310)
│   └── sections/ HeroCarousel.jsx (123), Sections.jsx (261), media.js (7)
└── utils/format.js (20)                     fmtVND, fmtDate, fmtDateTime
```

### 3.4 Thống kê dòng mã (số liệu thật, dùng được trong báo cáo)

| Phần | Số dòng | Ghi chú |
|---|---|---|
| Java (`backend/src`, gồm 4 lớp kiểm thử) | **6.445** | `wc -l` trên toàn bộ `*.java` |
| JavaScript/JSX (`frontend/src`) | **7.010** | 39 tệp |
| **Tổng** | **13.455** | — |

10 tệp backend lớn nhất: `AnalyticsAiService` 704, `DataSeeder` 476, `AnalyticsService` 340, `AssistantService` 297, `OrderService` 238, `AnalyticsController` 218, `Voucher` 210, `AuthService` 204, `AnalyticsInsightsService` 181, `Order` 171.

5 tệp frontend lớn nhất: `StoreLayout` 538, `Orders` 509, `Analytics` 506, `Products` 373, `Ui` 368.

---

## 4. Mô hình dữ liệu

### 4.1 Danh sách entity và bảng ánh xạ

| # | Entity | Bảng CSDL | Khóa chính | Quan hệ |
|---|---|---|---|---|
| 1 | `User` | `users` | `id` (IDENTITY) | `customerId` (Long, không phải FK JPA — liên kết mềm tới `customers.id`) |
| 2 | `Customer` | `customers` | `id` | được `Order.customer` và `Review` tham chiếu |
| 3 | `Product` | `products` | `id` | được `OrderItem.product`, `Review.product` tham chiếu |
| 4 | `Order` | `orders` | `id` | `@ManyToOne` → `Customer`; `@OneToMany(mappedBy="order", cascade=ALL, orphanRemoval=true)` → `OrderItem` |
| 5 | `OrderItem` | `order_items` | `id` | `@ManyToOne` → `Order` (`order_id`), `@ManyToOne` → `Product` (`product_id`) |
| 6 | `OrderStatusHistory` | `order_status_history` | `id` | `@ManyToOne` → `Order` (`order_id`) |
| 7 | `Review` | `reviews` | `id` | `@ManyToOne` → `Product`, `@ManyToOne` → `User`, `@ManyToOne` (nullable) → `Order` |
| 8 | `Voucher` | `vouchers` | `id` | không có FK |
| 9 | `AuthToken` | `auth_tokens` | `id` | `@ManyToOne(EAGER, optional=false)` → `User` (`user_id`) |
| 10 | `AnalyticsJob` | (bảng mặc định `analytics_job`) | `id` | không có FK |
| 11 | `AnalyticsSnapshot` | (bảng mặc định `analytics_snapshot`) | `id` | không có FK |

**Quan hệ tổng quát (dùng cho ERD):**
- `customers` 1—n `orders` (`orders.customer_id` NOT NULL)
- `orders` 1—n `order_items` (`order_items.order_id` NOT NULL, cascade ALL + orphanRemoval)
- `products` 1—n `order_items` (`order_items.product_id` NOT NULL)
- `orders` 1—n `order_status_history` (`order_status_history.order_id` NOT NULL)
- `products` 1—n `reviews`; `users` 1—n `reviews`; `orders` 1—n `reviews` (nullable)
- `users` 1—n `auth_tokens` (`auth_tokens.user_id` NOT NULL)
- `users` — `customers`: **liên kết mềm** qua cột `users.customer_id`, không ràng buộc khóa ngoại ở mức JPA. Đây là điểm cần nêu trung thực trong phần thiết kế CSDL.

### 4.2 Từ điển dữ liệu chi tiết

#### Bảng `users` — `User.java`

| Cột | Kiểu Java | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `name` | `String` | `@Column(nullable=false, length=120)` | Họ tên |
| `email` | `String` | `nullable=false, unique=true, length=120` | Email đăng nhập |
| `password_hash` | `String` | `nullable=false, length=255` | Băm PBKDF2 dạng `pbkdf2$<salt>$<hash>` |
| `phone` | `String` | `length=20` | Số điện thoại |
| `address` | `String` | `length=255` | Địa chỉ |
| `role` | `Role` (enum, `@Enumerated(STRING)`, `length=20`) | mặc định `CUSTOMER` | Vai trò: `ADMIN`, `CUSTOMER` |
| `customer_id` | `Long` | — | Liên kết mềm tới `customers.id` |
| `created_at` | `LocalDateTime` | — | Thời điểm tạo |

#### Bảng `customers` — `Customer.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `name` | `String` | `nullable=false, length=120` | Tên khách hàng |
| `email` | `String` | `nullable=false, unique=true, length=120` | Email |
| `phone` | `String` | `length=20` | Điện thoại |
| `address` | `String` | `length=255` | Địa chỉ giao hàng |

> **Lưu ý thiết kế:** `Customer` là hồ sơ khách hàng dùng cho đơn hàng; `User` là tài khoản đăng nhập. Hai bảng tách rời, liên kết qua `users.customer_id`. Quản trị viên có thể tạo `Customer` trực tiếp mà không cần tài khoản.

#### Bảng `products` — `Product.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `name` | `String` | `nullable=false, length=150` | Tên sản phẩm |
| `sku` | `String` | `nullable=false, unique=true, length=30` | Mã SKU (dạng `DF-001`) |
| `category` | `String` | `length=100` | Danh mục |
| `unit` | `String` | `length=20`, mặc định `"goi"` | Đơn vị tính |
| `price` | `Double` | — | Đơn giá |
| `stock` | `Integer` | mặc định `0` | Số lượng tồn |
| `description` | `String` | `length=500` | Mô tả |
| `image_url` | `String` | `length=255` | Đường dẫn ảnh |
| `avgRating` | `Double` | `@Transient` | Điểm đánh giá trung bình — **không lưu CSDL**, tính khi truy vấn |
| `ratingCount` | `Integer` | `@Transient`, mặc định `0` | Số lượt đánh giá — **không lưu CSDL** |

#### Bảng `orders` — `Order.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `order_code` | `String` | `nullable=false, unique=true, length=40` | Mã đơn, sinh tự động |
| `customer_id` | `Customer` | `@ManyToOne(LAZY)`, `nullable=false` | Khách đặt |
| `total_amount` | `Double` | `nullable=false`, mặc định `0.0` | Tổng tiền **sau** giảm giá |
| `status` | `Status` (enum STRING, `length=20`) | mặc định `PENDING` | `PENDING`, `CONFIRMED`, `SHIPPING`, `DELIVERED`, `CANCELLED` |
| `created_at` | `LocalDateTime` | `nullable=false` | Thời điểm tạo |
| `note` | `String` | `length=255` | Ghi chú |
| `payment_method` | `PaymentMethod` (enum STRING, `length=20`) | mặc định `COD` | `COD`, `TRANSFER` |
| `discount_amount` | `Double` | `nullable=false`, mặc định `0.0` | Số tiền được giảm |
| `voucher_code` | `String` | `length=40` | Mã voucher đã áp dụng |

**Sinh mã đơn** (`Order.generateCode()`):
```java
"DH" + yyyyMMddHHmmssSSS + String.format("%03d", (int)(Math.random()*1000))
```
→ tiền tố `DH` + 17 chữ số thời gian + 3 chữ số ngẫu nhiên.

**Cộng dồn tiền** (`Order.addItem()`): `totalAmount += item.getSubtotal()` với `subtotal = price * quantity`.

#### Bảng `order_items` — `OrderItem.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `order_id` | `Order` | `@ManyToOne(LAZY)`, `nullable=false`, `@JsonIgnore` | Đơn hàng |
| `product_id` | `Product` | `@ManyToOne(LAZY)`, `nullable=false` | Sản phẩm |
| `product_name` | `String` | `@NotBlank`, `nullable=false`, `length=150` | **Sao chép tên tại thời điểm đặt** |
| `quantity` | `Integer` | `@NotNull`, `@Min(1)` | Số lượng |
| `price` | `Double` | `@NotNull`, `@PositiveOrZero` | **Đơn giá tại thời điểm đặt** |

> Việc sao chép `productName` và `price` vào dòng đơn là thiết kế có chủ đích: bảo toàn dữ liệu lịch sử khi sản phẩm đổi tên/đổi giá.

#### Bảng `order_status_history` — `OrderStatusHistory.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `order_id` | `Order` | `@ManyToOne(LAZY)`, `nullable=false` | Đơn hàng |
| `status` | `Order.Status` | `@Enumerated(STRING)`, `nullable=false`, `length=20` | Trạng thái ghi nhận |
| `note` | `String` | `length=500` | Ghi chú của lần chuyển trạng thái |
| `created_at` | `LocalDateTime` | `nullable=false` | Thời điểm |

#### Bảng `reviews` — `Review.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `product_id` | `Product` | `@ManyToOne(LAZY)`, `nullable=false` | Sản phẩm được đánh giá |
| `user_id` | `User` | `@ManyToOne(LAZY)`, `nullable=false` | Người đánh giá |
| `order_id` | `Order` | `@ManyToOne(LAZY)`, **nullable** | Đơn hàng tương ứng (có thể rỗng) |
| `rating` | `Integer` | `@Min(1)`, `@Max(5)` | Số sao |
| `comment` | `String` | `length=1000` | Nội dung |
| `created_at` | `LocalDateTime` | `nullable=false` | Thời điểm |

#### Bảng `vouchers` — `Voucher.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `code` | `String` | `@NotBlank`, `nullable=false`, `unique=true`, `length=40` | Mã giảm giá |
| `type` | `Type` (enum STRING, `length=20`) | mặc định `AMOUNT` | `PERCENT`, `AMOUNT` |
| `discount_value` | `Double` | `@NotNull`, `@Positive`, `nullable=false` | Giá trị giảm (% hoặc số tiền) |
| `max_discount` | `Double` | — | Mức giảm tối đa (chỉ dùng cho `PERCENT`) |
| `min_order` | `Double` | — | Giá trị đơn tối thiểu |
| `start_date` | `LocalDate` | `nullable=false`, mặc định hôm nay | Ngày bắt đầu hiệu lực |
| `end_date` | `LocalDate` | `nullable=false` | Ngày hết hiệu lực |
| `quantity` | `Integer` | — | Tổng số lượt phát hành (`null` = không giới hạn) |
| `used_count` | `Integer` | `nullable=false`, mặc định `0` | Số lượt đã dùng |
| `active` | `Boolean` | `nullable=false`, mặc định `true` | Bật/tắt |
| `description` | `String` | `length=255` | Mô tả |
| `created_at` | `LocalDateTime` | — | Thời điểm tạo |

**Ghi chú kỹ thuật đáng nêu trong báo cáo:** cột `value` được đặt tên `discount_value` vì `value` là từ khoá dành riêng của H2 2.x (chú thích có sẵn trong mã nguồn). Đây là chi tiết cho thấy dự án từng chạy thử trên H2 trước khi chuyển sang MySQL.

#### Bảng `auth_tokens` — `AuthToken.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK, IDENTITY | Khóa chính |
| `token` | `String` | `unique=true`, `length=64` | Chuỗi token (32 byte ngẫu nhiên, Base64 URL-safe) |
| `user_id` | `User` | `@ManyToOne(EAGER)`, `nullable=false` | Chủ sở hữu token |
| `expires_at` | `LocalDateTime` | — | Hạn dùng |

#### Bảng `analytics_job` — `AnalyticsJob.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK | Khóa chính |
| `status` | `String` | `nullable=false`, `length=20`, mặc định `pending` | `pending` / `running` / `done` / `failed` |
| `created_at` | `LocalDateTime` | `nullable=false` | Thời điểm tạo |
| `updated_at` | `LocalDateTime` | `nullable=false` | Thời điểm cập nhật |
| `error` | `String` | `length=500` | Thông điệp lỗi (nếu có) |

#### Bảng `analytics_snapshot` — `AnalyticsSnapshot.java`

| Cột | Kiểu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `Long` | PK | Khóa chính |
| `payload_json` | `String` | `nullable=false`, `columnDefinition="TEXT"` | Toàn bộ kết quả phân tích dạng JSON |
| `created_at` | `LocalDateTime` | `nullable=false` | Thời điểm tạo |
| `period_days` | `Integer` | `nullable=false`, mặc định `7` | Số ngày của kỳ phân tích |
| `status` | `String` | `nullable=false`, `length=20`, mặc định `done` | Trạng thái |
| `source` | `String` | `nullable=false`, `length=20` | `"ai"` hoặc `"fallback"` |
| `error` | `String` | `length=500` | Lý do kỹ thuật khi phải dùng fallback |

### 4.3 Enum dùng trong hệ thống

| Enum | Giá trị | Nơi khai báo |
|---|---|---|
| `User.Role` | `ADMIN`, `CUSTOMER` | `model/User.java` |
| `Order.Status` | `PENDING`, `CONFIRMED`, `SHIPPING`, `DELIVERED`, `CANCELLED` | `model/Order.java` |
| `Order.PaymentMethod` | `COD` (giao hàng thu tiền), `TRANSFER` (chuyển khoản) | `model/Order.java` |
| `Voucher.Type` | `PERCENT`, `AMOUNT` | `model/Voucher.java` |

Nhãn tiếng Việt hiển thị trên giao diện (`components/StatusBadge.jsx`):
`PENDING` = "Chờ xử lý", `CONFIRMED` = "Đã xác nhận", `SHIPPING` = "Đang giao", `DELIVERED` = "Đã giao", `CANCELLED` = "Đã huỷ".

### 4.4 Lớp repository (truy vấn thật có trong mã)

| Repository | Phương thức tiêu biểu |
|---|---|
| `OrderRepository` | `findByOrderCodeIgnoreCase`, `findByStatusOrderByCreatedAtDesc`, `findAllWithItems` (`@Query` fetch join), `findByStatusWithItems`, `findPageIds`, `findPageIdsByStatus`, `findByIdsWithItems`, `countByStatus`, `findByCustomerIdWithItems`, `findByCustomerIdOrderByCreatedAtDesc`, `findByCustomerIdAndStatusOrderByCreatedAtDesc`, `sumTotalByStatusNotAndCreatedAtBetween`, `sumTotalByStatusNotAndCreatedAtAfter`, `sumTotalByStatus`, `revenueByDay`, `revenueByCategory`, `countByStatusAll`, `topProductsBySold` |
| `ProductRepository` | `findByStockLessThanEqual`, `search(@Param q)`, `findByCategory`, `findAllByOrderByIdDesc` |
| `CustomerRepository` | `search(@Param q)`, `findAllByOrderByIdDesc` |
| `ReviewRepository` | `findByProductIdOrderByCreatedAtDesc`, `countByProductId`, `existsByUserIdAndOrderId`, `existsByUserIdAndProductId`, `avgRatingFor`, `ratingSummaryFor` |
| `UserRepository` | `findByEmail`, `existsByEmail` |
| `VoucherRepository` | `findByCodeIgnoreCase`, `findAllByOrderByIdDesc` |
| `AuthTokenRepository` | `findByToken`, `deleteByToken`, `deleteByExpiresAtBefore` |
| `OrderStatusHistoryRepository` | `findByOrderIdOrderByCreatedAtAsc` |
| `AnalyticsJobRepository` | `findTopByOrderByCreatedAtDesc`, `findByStatus` |
| `AnalyticsSnapshotRepository` | `findTopByOrderByCreatedAtDesc` |

---

## 5. Vai trò người dùng thực tế

| Vai trò | Có trong code? | Quyền hạn thực tế |
|---|---|---|
| **Khách (chưa đăng nhập)** | Có (không phải enum — là trạng thái không có token) | Xem danh sách/chi tiết sản phẩm, xem đánh giá, dùng chatbox ở chế độ tra cứu công khai, đăng ký, đăng nhập |
| **`CUSTOMER`** (khách hàng đã đăng nhập) | Có | Đặt hàng, xem đơn **của chính mình**, xem dòng thời gian đơn của mình, cập nhật hồ sơ, đổi mật khẩu, viết đánh giá (có điều kiện), tra cứu đơn qua chatbox |
| **`ADMIN`** (quản trị viên) | Có | Toàn bộ API quản trị: sản phẩm (thêm/sửa/xoá/điều chỉnh tồn), khách hàng, đơn hàng (xem tất cả, đổi trạng thái, xoá), voucher, dashboard, analytics, export CSV, chatbox |
| **`SHIPPER`** (nhân viên giao hàng) | **KHÔNG CÓ** | — |
| **`STAFF`** / nhân viên bán hàng | **KHÔNG CÓ** | — |

> **Kết luận cho báo cáo:** hệ thống có **đúng 2 vai trò** trong enum `User.Role`. Mọi mô tả về vai trò shipper hay nhân viên kho trong bố cục mẫu đều phải ghi `[CẦN XÁC NHẬN]` (mục 15).

---

## 6. Xác thực và phân quyền (cơ chế tự cài đặt, KHÔNG dùng Spring Security / JWT)

### 6.1 Mô hình xác thực

- **Loại token:** opaque token (token mờ), **không phải JWT**. Token là 32 byte ngẫu nhiên (`TOKEN_BYTES = 32`) mã hoá Base64 URL-safe, **không chứa thông tin người dùng**, được lưu ở bảng `auth_tokens` kèm `expires_at`.
- **Thời hạn:** `TOKEN_TTL_SECONDS = 24 * 7 * 3600` → **7 ngày**.
- **Truyền token:** header `Authorization: Bearer <token>`.
- **Thu hồi:** đăng xuất xoá bản ghi token (`deleteByToken`). Token hết hạn bị xoá khi kiểm tra (`delete` trong `authenticate`) và bị dọn định kỳ (`purgeExpiredTokens` gọi `deleteByExpiresAtBefore` mỗi lần cấp token mới).
- **Nơi lưu phía client:** `localStorage` với khoá `df_token` (và `df_user` cho thông tin người dùng). Gặp HTTP 401, client tự xoá cả hai khoá.

### 6.2 Băm mật khẩu

| Tham số | Giá trị |
|---|---|
| Thuật toán | `PBKDF2WithHmacSHA256` (`SecretKeyFactory`) |
| Số vòng lặp | `ITERATIONS = 120_000` |
| Độ dài khoá | `KEY_LENGTH = 256` bit |
| Độ dài salt | `SALT_LENGTH = 16` byte, sinh bằng `SecureRandom` cho từng mật khẩu |
| Định dạng lưu | `pbkdf2$<salt Base64>$<hash Base64>` |
| So sánh | `constantTimeEquals` (chống tấn công định thời) |

**Đổi mật khẩu:** kiểm tra mật khẩu cũ (sai → `UnauthorizedException`), mật khẩu mới phải ≥ 6 ký tự (nếu không → `BadRequestException`).

### 6.3 Phân quyền — `config/AuthInterceptor.java`

Cài đặt `HandlerInterceptor.preHandle`, đăng ký trong `WebConfig` cho toàn bộ `/api/**`:

| Nhóm đường dẫn | Điều kiện | Quyền truy cập |
|---|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | — | Công khai |
| `GET /api/products*`, `GET /api/reviews*`, `GET /api/analytics/recommend` | theo method GET | Công khai |
| `GET /api/assistant/**` | GET | Công khai; **nếu có** Bearer hợp lệ thì gắn `user` vào request để tra cứu đơn của chính mình, token sai thì vẫn cho qua như khách |
| `GET /api/analytics/recommend` | GET | Công khai (khai báo dự phòng) |
| `/api/customers/**`, `/api/dashboard/**`, `/api/export/**` | mọi method | **Chỉ ADMIN** |
| `/api/analytics/**` (trừ `recommend`) | mọi method | **Chỉ ADMIN** |
| `/api/vouchers/**` với method ≠ GET | — | **Chỉ ADMIN** |
| `/api/products/**` với method ≠ GET | — | **Chỉ ADMIN** |
| `/api/orders/**` với `PUT` hoặc `DELETE` | — | **Chỉ ADMIN** |
| Còn lại (gồm `GET /api/auth/me`, `POST /api/auth/logout`, `GET /api/orders`, `POST /api/orders`, …) | — | Cần đăng nhập (bất kỳ vai trò) |

Sau khi xác thực, interceptor gắn đối tượng `User` vào request attribute `USER_ATTR = "user"`; controller lấy bằng `@RequestAttribute("user")`.

**Hệ quả cần nêu trung thực:** `GET /api/vouchers` **không** thuộc nhóm admin-only, nên khách đã đăng nhập vẫn đọc được danh sách voucher. Đây là điểm có thể nêu trong phần "hạn chế" của Chương 4.

### 6.4 Xử lý lỗi tập trung — `exception/GlobalExceptionHandler.java`

| Exception | HTTP status | Ghi chú |
|---|---|---|
| `UnauthorizedException` | **401** | Thiếu/sai/hết hạn token, không đủ quyền |
| `NotFoundException` | **404** | Không tìm thấy tài nguyên |
| `BadRequestException` | **400** | Vi phạm quy tắc nghiệp vụ |
| `MethodArgumentNotValidException` | **400** | Lỗi `@Valid`, trả về thông điệp của ràng buộc đầu tiên |
| `DataIntegrityViolationException` | **409** | "Du lieu da ton tai hoac bi rang buoc (co the trung SKU/email)" |
| `Exception` (còn lại) | **500** | Trả `ex.getMessage()` |

Ngoài ra `AnalyticsController` tự trả **429 Too Many Requests** khi vi phạm giãn cách 5 phút, và **202 Accepted** khi nhận job phân tích.

**CORS:** khai báo `@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})` trên các controller và cấu hình `CorsRegistry` trong `WebConfig`.

---

## 7. Danh sách API thật (46 endpoint)

Tổng hợp bằng cách đọc toàn bộ annotation `@RequestMapping` / `@GetMapping` / `@PostMapping` / `@PutMapping` / `@DeleteMapping` trong `controller/`.

### 7.1 Module Xác thực — `/api/auth` (6 endpoint) — `AuthController`

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 1 | POST | `/api/auth/register` | Công khai | Đăng ký tài khoản; tạo `User` vai trò `CUSTOMER` và một `Customer` liên kết |
| 2 | POST | `/api/auth/login` | Công khai | Đăng nhập, trả token + thông tin người dùng |
| 3 | GET | `/api/auth/me` | Cần đăng nhập | Thông tin người dùng hiện tại |
| 4 | POST | `/api/auth/logout` | Cần đăng nhập | Xoá token hiện tại |
| 5 | PUT | `/api/auth/me` | Cần đăng nhập | Cập nhật họ tên / điện thoại / địa chỉ; đồng bộ sang `Customer` |
| 6 | PUT | `/api/auth/me/password` | Cần đăng nhập | Đổi mật khẩu (kiểm tra mật khẩu cũ) |

### 7.2 Module Sản phẩm — `/api/products` (8 endpoint) — `ProductController`

| # | Method | Đường dẫn | Quyền | Tham số |
|---|---|---|---|---|
| 7 | GET | `/api/products` | Công khai | `q`, `category`, `sort` (`name`/`price`/`stock`), `order` (`asc`/`desc`, mặc định `asc`), `page`, `size` |
| 8 | GET | `/api/products/categories` | Công khai | — |
| 9 | GET | `/api/products/low-stock` | Công khai | `threshold` (mặc định 10) |
| 10 | GET | `/api/products/{id}` | Công khai | — |
| 11 | POST | `/api/products` | ADMIN | `@Valid @RequestBody Product` |
| 12 | PUT | `/api/products/{id}` | ADMIN | `@Valid @RequestBody Product` |
| 13 | PUT | `/api/products/{id}/stock` | ADMIN | `delta` (số nguyên, có thể âm) |
| 14 | DELETE | `/api/products/{id}` | ADMIN | — |

**Chi tiết `GET /api/products`:** nếu **không** truyền `page` và `size` thì trả về **mảng** sản phẩm; nếu truyền thì trả về record `PageProducts(items, total, page, size)`. `size` bị chặn trên ở 200. Sắp xếp không hợp lệ → `BadRequestException("Không hỗ trợ sắp xếp theo: …")`.

### 7.3 Module Khách hàng — `/api/customers` (5 endpoint) — `CustomerController` — **toàn bộ ADMIN**

| # | Method | Đường dẫn | Mô tả |
|---|---|---|---|
| 15 | GET | `/api/customers` | Danh sách, lọc theo `q` |
| 16 | GET | `/api/customers/{id}` | Chi tiết |
| 17 | POST | `/api/customers` | Thêm hồ sơ khách hàng |
| 18 | PUT | `/api/customers/{id}` | Cập nhật |
| 19 | DELETE | `/api/customers/{id}` | Xoá |

> Đây là quản lý **hồ sơ khách hàng**, **không phải** quản lý **tài khoản đăng nhập**. Không có API danh sách `User`, không có API khoá tài khoản, không có API đặt lại mật khẩu cho người khác.

### 7.4 Module Đơn hàng — `/api/orders` (6 endpoint) — `OrderController`

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 20 | GET | `/api/orders` | Cần đăng nhập | Nếu vai trò `CUSTOMER` → chỉ đơn của chính mình (`findByCustomer`); ngược lại → toàn bộ, có lọc `status`, phân trang `page`/`size` |
| 21 | GET | `/api/orders/{id}` | Cần đăng nhập | `CUSTOMER` xem đơn người khác → `NotFoundException` |
| 22 | POST | `/api/orders` | Cần đăng nhập | Tạo đơn (`OrderRequest`), xem luồng ở mục 8.1 |
| 23 | PUT | `/api/orders/{id}/status` | ADMIN | Đổi trạng thái, ghi thêm một dòng `order_status_history` |
| 24 | GET | `/api/orders/{id}/timeline` | Cần đăng nhập | Dòng thời gian trạng thái, sắp xếp tăng dần theo thời gian |
| 25 | DELETE | `/api/orders/{id}` | ADMIN | Xoá đơn |

### 7.5 Module Voucher — `/api/vouchers` (5 endpoint) — `VoucherController`

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 26 | GET | `/api/vouchers` | Cần đăng nhập (**không** admin-only) | Danh sách voucher |
| 27 | GET | `/api/vouchers/discount` | Cần đăng nhập | `code`, `orderTotal` → `{code, discount, finalTotal}` với `finalTotal = max(0, orderTotal - discount)` |
| 28 | POST | `/api/vouchers` | ADMIN | Tạo voucher |
| 29 | PUT | `/api/vouchers/{id}` | ADMIN | Cập nhật |
| 30 | DELETE | `/api/vouchers/{id}` | ADMIN | Xoá |

### 7.6 Module Đánh giá — `/api/reviews` (2 endpoint) — `ReviewController`

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 31 | GET | `/api/reviews` | Công khai | `productId` bắt buộc; trả đánh giá mới nhất trước |
| 32 | POST | `/api/reviews` | Cần đăng nhập (chỉ `CUSTOMER`) | Tạo đánh giá, xem điều kiện ở mục 8.2 |

### 7.7 Module Bảng điều khiển — `/api/dashboard` (5 endpoint) — `DashboardController` — **toàn bộ ADMIN**

| # | Method | Đường dẫn | Mô tả |
|---|---|---|---|
| 33 | GET | `/api/dashboard/summary` | `DashboardSummary`: `totalRevenue`, `revenueToday`, `totalOrders`, `pendingOrders`, `lowStockProducts`, `totalProducts`, `totalCustomers` |
| 34 | GET | `/api/dashboard/revenue-last-7-days` | Mảng `RevenuePoint(date, revenue)` cho 7 ngày gần nhất, **luôn đủ 7 điểm** (ngày không có đơn = 0), loại đơn `CANCELLED` |
| 35 | GET | `/api/dashboard/top-products` | 5 sản phẩm bán chạy nhất (`TOP_N = 5`), một truy vấn `GROUP BY` |
| 36 | GET | `/api/dashboard/orders-by-status` | Số đơn theo từng trạng thái, **luôn đủ 5 trạng thái** kể cả bằng 0 |
| 37 | GET | `/api/dashboard/inventory-low` | Sản phẩm có `stock <= 10` (`LOW_STOCK_THRESHOLD = 10`) |

### 7.8 Module Phân tích — `/api/analytics` (5 endpoint) — `AnalyticsController` — **toàn bộ ADMIN**

| # | Method | Đường dẫn | Mô tả |
|---|---|---|---|
| 38 | GET | `/api/analytics/snapshot` | `days` mặc định 7. Trả `{snapshot, data}`: `snapshot` là bản ghi `AnalyticsSnapshot` mới nhất (đã parse JSON), `data` là số liệu **tính trực tiếp từ CSDL** (`AnalyticsDataService.aggregate`) |
| 39 | POST | `/api/analytics/refresh` | `days` mặc định 7. Tạo `AnalyticsJob` trạng thái `pending`, chạy `runAnalysis` **bất đồng bộ** bằng `CompletableFuture.runAsync`, trả **202** `{jobId}`. Giới hạn **1 lần / 5 phút** (`REFRESH_COOLDOWN_MS = 300000`), vi phạm → **429** |
| 40 | GET | `/api/analytics/refresh/{id}` | `{jobId, status, error}` để frontend hỏi vòng trạng thái job |
| 41 | GET | `/api/analytics/segments/{segment}/customers` | `page` (0), `size` (10, chặn trên 50). Danh sách khách thuộc một cụm RFM. Tên cụm được **chuẩn hoá** chấp nhận cả có dấu và không dấu |
| 42 | GET | `/api/analytics/export/csv` | `days` mặc định 7. Trả CSV (có BOM UTF-8) gồm hai khối: doanh thu theo ngày và sản phẩm bán chạy |

**Chi tiết `aggregate(periodDays)`:** `days` bị kẹp trong `[7, 90]` (`MAX_DAYS = 90`); doanh thu/đơn theo ngày dùng một truy vấn `GROUP BY`; doanh thu theo danh mục dùng một truy vấn `GROUP BY`; top sản phẩm lấy 20 dòng (`TOP_N = 20`); trả record `AggregatedData(revenueSeries, topProducts, categoryRevenue, statusCounts, rfmSegments, lowStock, totalCustomers, totalRevenue, revenueToday, totalOrders, pendingOrders, lowStockCount)`.

### 7.9 Module Trợ lý ảo — `/api/assistant` (1 endpoint) — `AssistantController`

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 43 | GET | `/api/assistant/chat` | Công khai (có token thì cá nhân hoá) | `q` = câu hỏi; trả `Reply(text, products, order, quickReplies)` |

### 7.10 Module Xuất dữ liệu — `/api/export` (3 endpoint) — `ExportController` — **toàn bộ ADMIN**

| # | Method | Đường dẫn | Nội dung |
|---|---|---|---|
| 44 | GET | `/api/export/orders.csv` | Header: `MaDon,NgayTao,KhachHang,Email,SDT,DiaChi,PhuongThucTT,TrangThai,TongTien,GiamGia,Voucher,GhiChu` |
| 45 | GET | `/api/export/order-items.csv` | Header: `MaDon,NgayTao,KhachHang,SanPham,SKU,SoLuong,DonGia,ThanhTien` |
| 46 | GET | `/api/export/products.csv` | Xuất danh mục sản phẩm |

Cả ba đều thêm BOM `\uFEFF` để Excel đọc đúng tiếng Việt, dùng `Content-Disposition: attachment`.

### 7.11 Đối chiếu: endpoint frontend gọi nhưng backend KHÔNG có

Đọc `frontend/src/api/client.js` và đối chiếu với 46 endpoint trên:

| Hàm trong `client.js` | Đường dẫn gọi | Backend có? | Hệ quả |
|---|---|---|---|
| `getRfmSegments` | `GET /analytics/rfm` | **KHÔNG** | 404 |
| `getChurnRisk` | `GET /analytics/churn` | **KHÔNG** | 404 |
| `getForecast` | `GET /analytics/forecast?days=` | **KHÔNG** | 404 |
| `getDemandForecast` | `GET /analytics/demand` | **KHÔNG** | 404 |
| `getAnalyticsInsights` | `GET /analytics/insights?days=` | **KHÔNG** | 404 |
| `getRecommendations` | `GET /analytics/recommend?productId=&limit=` | **KHÔNG** (interceptor có whitelist nhưng **không controller nào ánh xạ**) | 404 — dùng ở `store/ProductDetail.jsx` |

> **Đây là phát hiện quan trọng, phải nêu trung thực trong Chương 4 (hạn chế) và trong phần kiểm thử.** Frontend có sẵn lớp gọi API cho các tính năng phân tích chuyên sâu, nhưng backend chưa mở endpoint tương ứng. Các hàm này **không** được trang `Analytics.jsx` gọi tới; trang này chỉ dùng `getAnalyticsSnapshot`, `postAnalyticsRefresh`, `getAnalyticsRefreshStatus`, `getSegmentCustomers`, `exportAnalyticsCsvUrl` — tất cả đều tồn tại.

---

## 8. Luồng nghiệp vụ (đọc từ service)

### 8.1 Tạo đơn hàng — `OrderService.create(OrderRequest)`

Trình tự thật trong mã (có `@Transactional`):

1. Tìm `Customer` theo `request.customerId()`; không có → `NotFoundException`.
2. Khởi tạo `Order(customer)`, gán `note`, gán `paymentMethod` (`COD` nếu null).
3. Với **từng dòng** trong `request.items()`:
   a. Tìm `Product` theo `productId`; không có → `NotFoundException`.
   b. `quantity <= 0` → `BadRequestException("So luong phai lon hon 0")`.
   c. `product.stock < quantity` → `BadRequestException("San pham '<tên>' khong du hang (con <n> <đơn vị>)")`.
   d. **Trừ tồn kho ngay** (`product.setStock(stock - qty)` + `save`).
   e. `order.addItem(new OrderItem(product, qty))` → cộng dồn `totalAmount`.
4. Nếu có `voucherCode`: tra `findByCodeIgnoreCase`; nếu tìm thấy **và** `voucher.isValid()` thì tính `discountFor(totalAmount)`, gán `voucherCode` + `discountAmount`, **tăng `usedCount` lên 1**.
5. `totalAmount = totalAmount - discount`, nếu âm thì đưa về `0.0`.
6. Lưu đơn.
7. Ghi một dòng lịch sử trạng thái `PENDING` với ghi chú "Don hang duoc tao".

> **Điểm cần nêu trung thực:** tồn kho bị trừ **ngay khi tạo đơn** (chưa cần duyệt). Nếu đơn bị huỷ, mã nguồn hiện tại **không thấy logic hoàn kho** — cần kiểm chứng lại ở Chương 4 trước khi khẳng định.

### 8.2 Điều kiện được đánh giá — `ReviewService.create(...)`

- Người dùng **phải** có vai trò `CUSTOMER`, nếu không → `BadRequestException("Chi khach hang moi duoc danh gia")`.
- **Nhánh A — không truyền `orderId`:**
  - Phải đã mua sản phẩm: tồn tại đơn (không `CANCELLED`) của khách chứa sản phẩm đó; nếu không → "Ban phai mua san pham nay moi duoc danh gia".
  - Mỗi người chỉ **1 đánh giá / 1 sản phẩm** (`existsByUserIdAndProductId`).
- **Nhánh B — có `orderId`:**
  - Đơn phải tồn tại và thuộc đúng khách đang đăng nhập.
  - Sản phẩm phải có trong đơn.
  - Mỗi người chỉ **1 đánh giá / 1 đơn** (`existsByUserIdAndOrderId`).
  - Đơn **phải ở trạng thái `DELIVERED`**, nếu không → "Chi danh gia duoc khi don da giao".
- Điểm đánh giá `@Min(1) @Max(5)`.

> **Lưu ý:** hai nhánh có quy tắc khác nhau (nhánh A không đòi `DELIVERED`, nhánh B đòi). Cần nêu rõ khi vẽ biểu đồ tuần tự để không mâu thuẫn.

### 8.3 Điều kiện hợp lệ của voucher — `Voucher.isValid()` và `Voucher.discountFor(orderTotal)`

`isValid()` = `active == true` **VÀ** hôm nay nằm trong `[startDate, endDate]` **VÀ** (`quantity == null` **hoặc** `usedCount < quantity`).

`discountFor(orderTotal)`:
- Không hợp lệ → **0**.
- Có `minOrder` mà `orderTotal < minOrder` → **0**.
- `PERCENT`: kẹp phần trăm vào `[0, 100]`, tính `orderTotal * pct / 100`, nếu có `maxDiscount` thì lấy `min(discount, maxDiscount)`.
- `AMOUNT`: giảm đúng `value`.
- Luôn trả `Math.min(discount, orderTotal)` → tổng tiền **không bao giờ âm**.

`VoucherService.applyDiscount(code, orderTotal)`: trả **0 và không ném ngoại lệ** trong mọi trường hợp không hợp lệ (mã rỗng, không tồn tại, hết hạn, chưa đạt đơn tối thiểu, `orderTotal <= 0`). `markUsed(id)` tăng `usedCount`.

`VoucherService.validate()`: kiểm tra `endDate >= startDate`, `quantity >= 0`, `PERCENT` thì `value <= 100`.

### 8.4 Dashboard — `DashboardService`

| Hằng số | Giá trị |
|---|---|
| `LOW_STOCK_THRESHOLD` | 10 |
| `DAYS` | 7 |
| `TOP_N` | 5 |

- `summary()`: `totalRevenue` = tổng `totalAmount` của **mọi** đơn trừ `CANCELLED` (mốc thời gian `2000-01-01`); `revenueToday` = như trên nhưng từ `00:00` hôm nay; `totalOrders = orderRepository.count()` (**bao gồm cả đơn huỷ**); `pendingOrders = countByStatus(PENDING)`; `lowStockProducts` = số sản phẩm `stock <= 10`; `totalProducts`; `totalCustomers`.
- `revenueLast7Days()`: khởi tạo đủ 7 ngày bằng 0 rồi cộng dồn, nên biểu đồ luôn liền mạch.
- `topProducts()`: một truy vấn `GROUP BY` (`topProductsBySold(CANCELLED)`) rồi lấy 5 dòng đầu. Chú thích trong mã ghi rõ đây là **tối ưu chống lỗi 502 trên cloud** so với cách cũ nạp toàn bộ đơn vào bộ nhớ — chi tiết này dùng tốt cho phần "tối ưu hiệu năng" của Chương 4.
- `ordersByStatus()`: khởi tạo `EnumMap` đủ 5 trạng thái rồi đếm.

---

## 9. Tính năng AI và phân tích đã cài đặt

> **Nguyên tắc nêu trong báo cáo:** dự án **không dùng Python, không huấn luyện mô hình học máy**. Toàn bộ phân tích là **thuật toán thống kê viết bằng Java**; thành phần "AI" duy nhất là **lời gọi OpenAI Chat Completions API**. Không được mô tả các mô hình như LSTM, XGBoost, K-means… vì mã nguồn không có.

### 9.1 Trợ lý ảo hai tầng — `AssistantService` + `OpenAiChatService`

**Tầng 1 — luật (rule-based), luôn chạy trước và luôn có kết quả:**

- Chuẩn hoá câu hỏi (`normalize`): chuyển chữ thường và **bỏ dấu toàn bộ** tiếng Việt (bảng ánh xạ `đ→d`, `ă/â/á/à/ả/ã/ạ→a`, …). Nhờ vậy "giao hàng" và "giao hang" cho cùng kết quả.
- **Tra cứu đơn theo mã:** regex `ORDER_CODE = Pattern.compile("(?:DH|dh)?\\s*([0-9]{8,})")`. Nếu người dùng **chưa đăng nhập** → trả lời yêu cầu đăng nhập. Nếu đã đăng nhập → tìm đơn theo mã **và** kiểm tra đơn thuộc đúng khách đó.
- **8 nhóm câu hỏi thường gặp (FAQ)** theo thứ tự ưu tiên, dò bằng `contains` trên chuỗi đã bỏ dấu:
  1. giao hàng / vận chuyển / shipping / bao lâu / khi nào nhận
  2. thanh toán / trả tiền / chuyển khoản / cod / tiền mặt
  3. đổi trả / trả hàng / hoàn tiền
  4. khuyến mãi / voucher / mã giảm / giảm giá
  5. liên hệ / hỗ trợ / hotline / email
  6. đăng nhập / đăng ký / tạo tài khoản / mật khẩu
  7. sản phẩm / có gì / bán gì
- **Tìm sản phẩm:** loại bỏ các từ dừng ("tim", "tim kiem", "co", "ban", "cho toi", "hien thi", "muon mua", "gia bao nhieu"…), gọi `productService.search(query)` và **giới hạn 5 kết quả**.
- Trả về record `Reply(String text, List<ProductHit> products, OrderHit order, List<String> quickReplies)`.
- **Gợi ý câu hỏi nhanh** (`quickPrompts()`): "Tìm mì gói", "Tìm hạt điều", "Chính sách giao hàng", "Thanh toán như thế nào?".
- Định dạng ngày giờ hiển thị: `DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")`.

**Tầng 2 — LLM (tuỳ chọn):**

- Bật/tắt theo sự tồn tại của biến môi trường: `LLM_ENABLED = OPENAI_KEY != null && !OPENAI_KEY.isBlank()`. **Không có khoá thì tầng 1 vẫn trả lời đầy đủ** — đúng yêu cầu "không bịa, chỉ diễn đạt lại".
- Hàm `polish()` / `callLLM()` chỉ **diễn đạt lại** nội dung đã có từ tầng luật. Nếu lỗi / quá thời gian / không có khoá → **quay về nguyên văn tầng luật**.
- Mô hình mặc định: `System.getenv("OPENAI_MODEL")`, nếu không có thì `gpt-4o-mini`.
- Timeout kết nối `5` giây, timeout yêu cầu `15` giây.

**`OpenAiChatService`:**

| Hạng mục | Giá trị |
|---|---|
| Endpoint | `https://api.openai.com/v1/chat/completions` |
| HTTP client | `java.net.http.HttpClient`, `connectTimeout = 10s`, `followRedirects = NORMAL` |
| Khoá | đọc từ `System.getenv("OPENAI_API_KEY")` — **không nằm trong repo** |
| Cờ bật | `ENABLED = KEY != null && !KEY.isBlank()` |
| Mô hình mặc định | **`gpt-5-mini`** ⚠️ khác với `gpt-4o-mini` ở `AssistantService` và `DEPLOY.md` (xem mục 16) |
| Xử lý lỗi | gặp HTTP 400 thì thử lại **một lần không kèm `response_format`**; mọi lỗi khác trả `null` |

### 9.2 Phân tích RFM — `AnalyticsService.rfmSegments()` và `segmentLabel(RFM)`

**RFM tính từ dữ liệu thật** (`computeRfm()`), bỏ qua đơn `CANCELLED`:

- `recency` = số ngày từ đơn gần nhất tới hôm nay; khách **chưa có đơn** được gán `recency = -1` (và **bị loại khỏi** phép tính trung bình recency của cụm).
- `frequency` = số đơn.
- `monetary` = tổng `totalAmount`.

**Ngưỡng phân cụm (đọc nguyên từ mã):**

| Thứ tự | Điều kiện | Cụm |
|---|---|---|
| 1 | `recency < 0` | `Ro bo` (Rời bỏ) |
| 2 | `f >= 4` và `m >= 150.000` và `r <= 15` | `VIP` |
| 3 | `f >= 2` và `m >= 50.000` và `r <= 45` | `Trung thanh` |
| 4 | `f == 1` và `r <= 30` | `Moi` |
| 5 | `r > 90` | `Ro bo` |
| 6 | `r > 45` hoặc `f == 1` | `Co nguy co` |
| 7 | còn lại | `Trung thanh` |

Thứ tự sắp xếp hiển thị: `VIP` 0, `Trung thanh` 1, `Moi` 2, `Co nguy co` 3, `Ro bo` 4.

### 9.3 Điểm nguy cơ rời bỏ — `AnalyticsService.churnRisk()`

Công thức thật:

```
rNorm  = (recency < 0) ? 1.0 : min(1.0, recency / 90.0)
fScore = 1.0 - min(1.0, frequency / 5.0)
mScore = 1.0 - min(1.0, monetary / 100000.0)
score  = (rNorm*0.5 + fScore*0.3 + mScore*0.2) * 100      // thang 0–100
```

Phân mức và gợi ý hành động:

| Mức | Điều kiện | Gợi ý (nguyên văn trong mã) |
|---|---|---|
| `CAO` | `score >= 70` | "Gui voucher gia tri cao + khao sat ly do roi bo" |
| `VUA` | `40 <= score < 70` | "Gui voucher thoi han 7 ngay + nhac lai san pham da mua" |
| `THAP` | `score < 40` | "Giu lien lien he, gui tin moi me nha do" |

Kết quả sắp xếp **giảm dần** theo `churnScore`.

### 9.4 Dự báo doanh thu — hai cách song song

**(a) `AnalyticsService.forecastRevenue(days)` — theo thứ trong tuần:**

- `days` kẹp trong `[1, 30]`.
- Lấy 60 ngày gần nhất, bỏ đơn `CANCELLED`, cộng doanh thu theo **thứ trong tuần** (0–6) và đếm số ngày có dữ liệu cho từng thứ.
- Với mỗi ngày `i = 1..days`: `dowAvg` = trung bình doanh thu của thứ đó (nếu chưa có dữ liệu thì dùng trung bình chung); `forecastQty = round(forecastRev / avgItemPrice)` với `avgItemPrice` = giá trung bình sản phẩm (mặc định 30.000 nếu không có sản phẩm).

**(b) `ForecastEngine` — mô hình chuỗi thời gian:**

| Hạng mục | Giá trị |
|---|---|
| Hằng số | `HORIZON = 30`, `MIN_TRAIN = 14` |
| API công khai | `forecast(List<Double>, LocalDate) → ForecastOutput`; `backtest(List<Double>, method) → ForecastResult`; `forecastOne(List<Double>, method, ahead)` |
| Kết quả | `ForecastResult(method, mae, rmse, mape)`, `ForecastPoint(date, value, lower, upper)`, `ForecastOutput(method, mae, rmse, mape, …)` |
| Vai trò | **mốc đối chứng độc lập bằng Java** cho phần dự báo do LLM sinh ra — dùng để kiểm tra chéo, không phải mô hình học sâu |

### 9.5 Dự báo nhu cầu theo sản phẩm — `AnalyticsService.demandForecastByProduct()`

- Cửa sổ 60 ngày, bỏ đơn `CANCELLED`, cộng dồn số lượng bán theo sản phẩm.
- `daily = round(tổngQty / 60)`; `forecast7 = daily * 7`.
- Gợi ý: `forecast7 == 0` → "Chua co du lieu ban - nhap luu vua du"; `stock < forecast7` → "Can nhap them (forecast7 - stock) <đơn vị>"; ngược lại → "Ton kho du cho 7 ngay".
- Sắp xếp: sản phẩm **cần nhập gấp** lên đầu, rồi theo `forecast7` giảm dần.

### 9.6 Gợi ý sản phẩm — `AnalyticsService.recommendForProduct(productId, limit)`

- **Đồng mua (co-purchase):** đếm số lần một sản phẩm khác xuất hiện cùng đơn với sản phẩm đang xem.
- **Điểm số:** `score = coCount / buyCount` (tần suất đồng xuất hiện), làm tròn 2 chữ số.
- Sắp xếp giảm dần theo `score`; nếu chưa đủ `limit` thì **bổ sung** bằng top sản phẩm bán chạy với `score = 0.1`.
- **Không có endpoint HTTP** cho tính năng này (xem mục 7.11) — logic tồn tại nhưng chưa mở ra ngoài.

### 9.7 Pipeline phân tích bất đồng bộ — `AnalyticsAiService.runAnalysis(periodDays, jobId)`

| Hằng số | Giá trị |
|---|---|
| `FORECAST_HORIZON_DAYS` | 30 |
| `DEMAND_TOP_N` | 12 |
| `Locale` | `vi-VN` |

**Trình tự thật:**

1. Đọc job, đặt `status = "running"`, lưu.
2. `dataService.aggregate(periodDays)` → dữ liệu tổng hợp thật.
3. `forecastEngine.forecast(series, start)` → dự báo **mốc Java** (`statOut`).
4. Nếu `OpenAiChatService.isEnabled()` → gọi `openAiChatService.chat(systemPrompt(), userPrompt(agg, statOut))`, bọc `try/catch`.
5. Nếu có văn bản AI: parse JSON; nếu là object thì chạy `AnalyticsValidator.validate(parsed, dbCustomers, dbAvgRevenue)`.
   - Validator **báo lỗi** → **thử lại 1 lần**; vẫn lỗi → `saveFallback(..., "Validator fail: …")` và kết thúc job ở trạng thái `done`.
   - Validator **không báo lỗi** → `AnalyticsValidator.fixRfmTotals(parsed, dbCustomers)`, gắn metadata `source="ai"`, `created_at`, `period_days`, lưu snapshot, kết thúc job `done`.
6. Nếu không có AI / JSON sai / không parse được → **fallback hoàn toàn bằng rule Java**, lý do ghi vào cột `error` (`"OpenAI khong phan hoi (het quota/loi)"` hoặc `"JSON khong hop le"`), `source = "fallback"`.
7. Ngoại lệ toàn cục → `saveFallbackEmpty` + job `failed`.

**Bộ sinh fallback (10 hàm private):** `buildFallbackSummary`, `buildKpiInsights`, `addInsight`, `trend`, `buildRevenueForecast`, `buildDemandForecast`, `stockRisk`, `buildRfmSegments`, `segmentInsight`, `segmentAction`, `buildChurnRisk`, `buildAnomalies`, `buildRecommendations`, `saveSnapshot`, `finish`, `systemPrompt`, `userPrompt`.

### 9.8 Bộ kiểm tra dữ liệu AI — `AnalyticsValidator.validate(ai, dbCustomerCount, dbAvgRevenue)`

**Bắt buộc có:** `summary` (chuỗi), `kpi_insights` (mảng), `revenue_forecast` (object), `demand_forecast` (mảng), `rfm_segments` (mảng), `churn_risk` (object), `anomalies` (mảng), `recommendations` (mảng).

**Kiểm tra `revenue_forecast.points`:**
- Không được rỗng.
- Mỗi điểm phải có đủ `value`, `lower`, `upper`.
- Không được `NaN`, không được âm.
- Phải thoả `lower <= value <= upper`.
- **Đối chiếu chéo:** dự báo của AI lệch quá **50%** so với thống kê Java → báo lỗi.
- `rfm_segments.avg_recency_days` không được âm hoặc `NaN`.

**Kiểm tra chéo khác:** `dbCustomerCount` (tổng khách phải khớp CSDL), `dbAvgRevenue` (doanh thu trung bình).

**Hàm hỗ trợ:** `fixRfmTotals(parsed, dbCustomers)`.

> Đây là cơ chế **chống bịa số liệu** ở tầng kiến trúc, rất đáng đưa vào Chương 2/Chương 4: LLM chỉ được diễn đạt, còn con số phải khớp thống kê Java và CSDL.

### 9.9 Mã chết cần ghi nhận

`AnalyticsInsightsService` (181 dòng) **không được inject ở bất kỳ đâu** (đã grep toàn bộ `*.java`). Không nên mô tả như một thành phần đang hoạt động; nếu nhắc thì ghi rõ là mã chưa dùng.

---

## 10. Frontend: định tuyến, trang, thành phần

### 10.1 Bảng định tuyến — `App.jsx`

| Đường dẫn | Thành phần | Bảo vệ | Ghi chú |
|---|---|---|---|
| `/login` | `pages/Login` | công khai | Có gợi ý tài khoản demo |
| `/register` | `pages/Register` | công khai | |
| `/admin` | `components/Layout` | `RequireAuth role="ADMIN"` | Trang quản trị, có `index` = Dashboard |
| `/admin/products` | `pages/Products` | ADMIN | |
| `/admin/customers` | `pages/Customers` | ADMIN | |
| `/admin/orders` | `pages/Orders` | ADMIN | |
| `/admin/vouchers` | `pages/Vouchers` | ADMIN | |
| `/admin/analytics` | `pages/Analytics` | ADMIN | |
| `/store` | `store/StoreHome` | công khai | `StoreLayout` bao ngoài |
| `/store/product/:id` | `store/ProductDetail` | công khai | |
| `/store/checkout` | `store/Checkout` | — | |
| `/store/orders` | `store/MyOrders` | — | |
| `/store/profile` | `store/Profile` | — | |
| `/` | `HomeRedirect` | — | ADMIN → `/admin`, còn lại → `/store` |

Thanh điều hướng `StoreLayout`: "Sản phẩm" (`/store`), "Đơn của tôi" (`/store/orders`), "Hồ sơ" (`/store/profile`).

`index.html`: `lang="vi"`, tiêu đề "DryFood — Hệ thống thương mại thực phẩm khô".

### 10.2 Trang và chức năng theo trang

| Trang | Chức năng thật (đọc từ mã) | API dùng |
|---|---|---|
| `Dashboard` (156) | 4 thẻ KPI (tổng doanh thu, doanh thu hôm nay, tổng đơn, tồn kho thấp), biểu đồ 7 ngày, top sản phẩm, đơn theo trạng thái, cảnh báo tồn kho, nút xuất CSV đơn hàng và dòng đơn | `getDashboardSummary`, `getRevenue7Days`, `getTopProducts`, `getOrdersByStatus`, `getInventoryLow`, `exportUrl` |
| `Products` (373) | Danh sách + tìm theo tên/SKU/danh mục, modal thêm/sửa, modal điều chỉnh tồn kho (`delta`, cho phép âm), xoá | `getProducts`, `createProduct`, `updateProduct`, `deleteProduct`, `adjustStock`, `getCategories` |
| `Customers` (215) | Danh sách, tìm kiếm, thêm/sửa/xoá hồ sơ khách | `getCustomers`, `createCustomer`, `updateCustomer`, `deleteCustomer` |
| `Orders` (509) | Lọc theo 5 trạng thái, phân trang `PAGE_SIZE = 100`, xem chi tiết, đổi trạng thái (kèm ghi chú), xoá, **tạo đơn thủ công** (chọn khách, chọn sản phẩm, nhập ghi chú) | `getOrders`, `getOrder`, `getOrderTimeline`, `updateOrderStatus`, `deleteOrder`, `createOrder` |
| `Vouchers` (259) | Danh sách, thêm/sửa/xoá voucher (`PERCENT`/`AMOUNT`, `minOrder`, `maxDiscount`, khoảng ngày, số lượng) | `getVouchers`, `createVoucher`, `updateVoucher`, `deleteVoucher` |
| `Analytics` (506) | Chọn kỳ 7/…/90 ngày, nút "Phân tích lại", **hỏi vòng trạng thái job** bằng `setInterval`, hiển thị snapshot AI, biểu đồ doanh thu, top sản phẩm, cơ cấu trạng thái, doanh thu theo danh mục, bảng cụm RFM **bấm để xem danh sách khách trong cụm** (modal, phân trang 10), xuất CSV | `getAnalyticsSnapshot`, `postAnalyticsRefresh`, `getAnalyticsRefreshStatus`, `getSegmentCustomers`, `exportAnalyticsCsvUrl` |
| `Login` / `Register` | Đăng nhập/đăng ký; đăng nhập xong ADMIN → `/admin`, còn lại → `/store` | `login`, `register` |
| `StoreHome` (284) | `HeroCarousel`, `MiniBanners`, `UspsStrip`, `CategoryIconRow`, lưới sản phẩm, `BannerStrip`, ô tìm kiếm + hàng `CategoryChip`, `EmptyState`, `NewsSection` | `getProducts`, `getCategories` |
| `ProductDetail` (325) | Ảnh, mô tả, tồn kho, đánh giá + form viết đánh giá, nút thêm vào giỏ | `getProduct`, `getReviews`, `createReview`, **`getRecommendations` (404 — xem 7.11)** |
| `Checkout` (253) | Chọn `paymentMethod` (`COD`/`TRANSFER`), nhập mã voucher → xem trước giảm giá, đặt hàng | `previewVoucher`, `createOrder` |
| `MyOrders` (222) | Lọc theo trạng thái, xem chi tiết đơn | `getOrders`, `getOrder`, `getOrderTimeline` |
| `Profile` (108) | Sửa họ tên/điện thoại/địa chỉ (email chỉ đọc), đổi mật khẩu | `updateProfile`, `changePassword` |
| `AssistantChat` (181) | Khung chat nổi, hiển thị câu trả lời, thẻ sản phẩm, thẻ đơn hàng, nút câu hỏi nhanh | `assistantChat` |

### 10.3 Lớp gọi API — `api/client.js`

- `BASE = '/api'`, dùng `fetch`.
- Token đọc từ `localStorage['df_token']`, gắn header `Authorization: Bearer …`.
- **401** → xoá `df_token` và `df_user`.
- **204** → trả `null`.
- Thông điệp lỗi lấy từ `data.message || data.error`.

### 10.4 Trạng thái phía client

- `auth/AuthContext.jsx`: quản lý người dùng đăng nhập, đọc/ghi `localStorage`.
- `store/CartContext.jsx`: giỏ hàng lưu ở `localStorage` khoá **`df_cart`**, tuần tự hoá `JSON.stringify(items)` → giỏ hàng tồn tại qua lần tải lại trang, chỉ ở phía trình duyệt (**không** có bảng giỏ hàng trong CSDL).

### 10.5 Nhận diện thị giác (dùng cho Chương 4 — Thiết kế giao diện)

| Yếu tố | Giá trị |
|---|---|
| Font | Be Vietnam Pro (`@fontsource/be-vietnam-pro`, tự host) |
| Màu chủ đạo | `FOREST '#1b4437'`, `AMBER '#c98a2b'`, `FOREST_400 '#6ba78f'` |
| Màu ngữ nghĩa | `ROSE '#e11d48'`, `EMERALD '#10b981'`, `SKY '#0ea5e9'` |
| Định hướng thiết kế | ghi trong `DESIGN.md`: "Fresh Market (chợ thực phẩm tươi)" |
| Định dạng tiền | `Intl.NumberFormat('vi-VN', { maximumFractionDigits: 0 })` |
| Định dạng ngày | `toLocaleDateString('vi-VN')` dd/mm/yyyy |

### 10.6 Thông tin liên hệ và các chỗ còn để trống

`store/siteConfig.js` là **nguồn duy nhất** cho số điện thoại/nhân sự liên hệ (các component khác import từ đây, không hard-code).

- Liên hệ thật đang có: **Phan Hữu Quang** — 0358 391 642; **Đặng Thành Nam** — 0343 472 217.
- Giờ làm việc hiển thị: "08h - 20h (Thứ 2 đến Chủ nhật)".
- Còn để trống (giá trị `'Đang cập nhật'` kèm `// TODO`): **email cửa hàng**, **địa chỉ cửa hàng**, **email nhận CV** (`RECRUIT_EMAIL`), **địa chỉ 2 cửa hàng** trong danh sách cửa hàng (Hà Nội, TP.HCM).

`store/footerContent.js` (310 dòng) chứa nội dung các trang tĩnh mở bằng `InfoModal`: chính sách đổi trả, phí vận chuyển, danh sách cửa hàng, tuyển dụng… Nhiều chỗ vẫn là khung chờ điền.

> **Hệ quả cho báo cáo:** các màn hình phụ thuộc thông tin liên hệ/địa chỉ thật sẽ hiển thị "Đang cập nhật". Phải ghi nhận trung thực, **không** tự bịa địa chỉ.

---

## 11. Dữ liệu mẫu — `config/DataSeeder.java`

Chỉ chạy khi CSDL **rỗng**: `if (productRepository.count() > 0) return;`.

| Đối tượng | Số lượng | Chi tiết |
|---|---|---|
| `Product` | **165** | 15 sản phẩm gốc khai báo tường minh (`DF-001` … `DF-015`, 7 danh mục) + 150 sản phẩm sinh thêm (`DF-016` … `DF-165`) |
| `Customer` | **300** | |
| `User` | **120** | Vai trò `CUSTOMER`, liên kết tới `Customer` |
| `Voucher` | **20** | Loại `PERCENT`, `maxDiscount = 50000 + random*10000` |
| `Order` | **1.000** | Rải trong **365 ngày** gần nhất |
| `OrderItem` | 1–4 dòng/đơn | Số lượng mỗi dòng 1–5 |
| `Review` | **~800** | |
| Tài khoản quản trị | 1 | **`admin@dryfood.vn` / `admin123`** (in ra console khi seed) |

**7 danh mục sản phẩm thật:** `Mi - bun`, `Thit`, `Hai san`, `Hat - an vat`, `Trai cay kho`, `Rau cu`, và nhóm bánh kẹo/gia vị sinh thêm.

**Phân bố trạng thái đơn khi seed:** trọng số `{DELIVERED×4, SHIPPING×2, CONFIRMED×1, PENDING×1, CANCELLED×1}`.
**Phân bố phương thức thanh toán:** trọng số `{COD×3, TRANSFER×2}`.
**Phân bố số sao đánh giá** (`weightedRating()`): 5★ 55%, 4★ 25%, 3★ 10%, 2★ 7%, 1★ 3%.
Bình luận mẫu chia 3 nhóm: khen (`good[]`), chê (`bad[]`), trung tính (`mid[]`).

> **Bắt buộc nêu trong Chương 4:** mọi số liệu trong báo cáo là **kết quả chạy trên dữ liệu mô phỏng do `DataSeeder` sinh**, không phải dữ liệu kinh doanh thật. Phải ghi rõ để không vi phạm tính trung thực học thuật.

---

## 12. Kiểm thử hiện có

`backend/src/test/java` chỉ có **4 lớp**, tổng **16 phương thức `@Test`**:

| Lớp | Số `@Test` | Phạm vi |
|---|---|---|
| `service/analytics/AnalyticsValidatorTest` | 5 | Kiểm tra bộ validate dữ liệu AI |
| `service/analytics/RfmRecencyTest` | 4 | Tính recency trong RFM |
| `service/OpenAiParseTest` | 4 | Phân tích JSON trả về từ OpenAI |
| `service/analytics/ForecastEngineTest` | 3 | Mốc dự báo của `ForecastEngine` |

**Không có:** kiểm thử controller, kiểm thử service nghiệp vụ (đơn hàng, voucher, đánh giá), kiểm thử tích hợp, kiểm thử frontend.

> **Hệ quả:** bảng trường hợp kiểm thử ở mục 4.5 của Chương 4 **phải để cột kết quả là `[CẦN CHẠY KIỂM THỬ]`** với mọi trường hợp chưa thực sự chạy. Chỉ 16 test hiện có mới được ghi "đã có kiểm thử tự động".

---

## 13. Mục bố cục được yêu cầu nhưng **CHƯA CÓ** trong mã nguồn

> Đây là danh sách chính thức các mục `[CẦN XÁC NHẬN]` của Giai đoạn 0. Nhóm cần quyết định: **bổ sung code** hoặc **bỏ mục khỏi báo cáo**.

| # | Mục trong bố cục | Trạng thái trong code | Đề xuất xử lý |
|---|---|---|---|
| 1 | **Vai trò Shipper** và "Shipper cập nhật trạng thái đơn" (mục 3.3) | **Không có.** Enum `User.Role` chỉ có `ADMIN`, `CUSTOMER`. Không có trường shipper trên `Order`. `PUT /api/orders/{id}/status` chỉ ADMIN gọi được | Bỏ mục shipper, **hoặc** thêm vai trò + endpoint (phải sửa code, ngoài phạm vi được phép) |
| 2 | **Phân công shipper** cho đơn (mục 3.3) | **Không có** | Bỏ |
| 3 | **Quy trình liên hệ** / "Xem và trả lời liên hệ" (mục 3.3, 3.4b) | **Không có** `Contact` entity, không có bảng, không có API, không có trang quản trị. Chỉ có **nội dung tĩnh** về liên hệ trong `footerContent.js` + modal `InfoModal` | Bỏ mục "quản lý liên hệ"; chỉ mô tả **kênh liên hệ tĩnh** (hotline/zalo/form hiển thị) |
| 4 | **Thống kê doanh thu theo tháng** (mục 3.3) | **Không có.** `DashboardService` chỉ có 7 ngày; `AnalyticsDataService` nhóm theo **ngày**, tối đa 90 ngày. Không có truy vấn `GROUP BY MONTH` | Thay bằng "doanh thu theo ngày/7 ngày/90 ngày" (có thật), hoặc nhóm tự bổ sung |
| 5 | **Class diagram "liên hệ"** (mục 3.4c) | Không có entity | Bỏ |
| 6 | **Class diagram "giỏ hàng và chi tiết giỏ hàng"** (mục 3.4c) | **Không có bảng giỏ hàng trong CSDL.** Giỏ hàng chỉ là state React + `localStorage['df_cart']` | Vẽ class diagram mức **lớp frontend** (`CartContext`, `CartDrawer`), ghi rõ không có bảng CSDL |
| 7 | **Quản lý tài khoản** (hiển thị, thêm, xoá tài khoản đăng nhập) (mục 3.3) | **Không có** API quản lý `User`. `CustomerController` chỉ quản lý **hồ sơ khách hàng**. Không có danh sách tài khoản, không khoá, không đặt lại mật khẩu | Đổi thành "Quản lý hồ sơ khách hàng" (có thật), hoặc bổ sung code |
| 8 | **Quên mật khẩu / đặt lại mật khẩu** | **Không có.** Chỉ có đổi mật khẩu khi biết mật khẩu cũ | Bỏ hoặc ghi vào "hướng phát triển" |
| 9 | **Cổng thanh toán trực tuyến** | **Không có.** `TRANSFER` chỉ là **nhãn** phương thức, không tích hợp VNPay/MoMo/Stripe | Ghi rõ trong hạn chế |
| 10 | **Giới hạn số lần dùng voucher theo từng người** | **Không có.** Chỉ có `usedCount` tổng và `quantity` tổng | Ghi vào hạn chế |
| 11 | **Hoàn kho khi huỷ đơn** | **Chưa thấy** trong `OrderService`. Tồn kho bị trừ lúc tạo đơn | Cần kiểm chứng lại; nếu đúng thì ghi vào hạn chế |
| 12 | **6 endpoint analytics phía frontend gọi nhưng backend không có** (`/rfm`, `/churn`, `/forecast`, `/demand`, `/insights`, `/recommend`) | **Không tồn tại** ở backend → 404 | Ghi trung thực vào mục hạn chế + kiểm thử; **không** mô tả như đang hoạt động |
| 13 | **`AnalyticsInsightsService` (181 dòng)** | **Mã chết**, không được inject | Không mô tả như thành phần hoạt động |
| 14 | **Ảnh sản phẩm thật** | `backend/src/main/resources/static/images/` **rỗng (0 tệp)**. Ảnh tham chiếu qua `imageUrl` | Cần nhóm cung cấp ảnh hoặc dùng đường dẫn ngoài |
| 15 | **Kiểm thử chức năng** (bảng test case Chương 4) | Chỉ có 16 unit test, **không có** test controller/service/integration | Cột kết quả để `[CẦN CHẠY KIỂM THỬ]` |
| 16 | **Số liệu đánh giá độ chính xác mô hình** | Không có kết quả đo trên dữ liệu thật. `ForecastEngine.backtest` **có** trả MAE/RMSE/MAPE nhưng chưa có báo cáo kết quả chạy | Nếu cần số liệu, phải chạy thật rồi ghi; nếu không, ghi `[CẦN CHẠY KIỂM THỬ]` |

---

## 14. Sai lệch giữa tài liệu dự án và mã nguồn (phải nêu, không được tự chọn một bên)

| # | Tài liệu nói | Mã nguồn thực tế |
|---|---|---|
| 1 | `PRODUCT.md`: "In-memory H2 database" | `application.properties`: **MySQL** (`com.mysql.cj.jdbc.Driver`, `MySQLDialect`, `ddl-auto=update`). Chỉ còn dấu vết H2 trong chú thích đặt tên cột `discount_value` |
| 2 | `DEPLOY.md`: `OPENAI_MODEL` mặc định `gpt-4o-mini` | `OpenAiChatService.MODEL` mặc định **`gpt-5-mini`**; `AssistantService` và `AnalyticsInsightsService` mặc định **`gpt-4o-mini`** → **ba chỗ không thống nhất** |
| 3 | `AuthInterceptor` whitelist `GET /api/analytics/recommend` | **Không controller nào ánh xạ đường dẫn này** → 404 |
| 4 | `api/client.js` có 6 hàm gọi analytics nâng cao | Backend chỉ có 5 route analytics, không có 6 route đó → 404 |
| 5 | `DESIGN.md` mô tả "Fresh Market" | Giao diện thực tế dùng bảng màu `FOREST/AMBER` như mục 10.5 — cần đối chiếu khi viết Chương 4 |

---

## 15. Những gì cần ghi `[CẦN KIỂM TRA]` khi viết tài liệu tham khảo

Chưa kiểm chứng tập/số trang/năm cho các nguồn sau, nên khi viết Chương 2 và mục Tài liệu tham khảo phải để `[CẦN KIỂM TRA]` cho tới khi người viết mở tài liệu gốc xác nhận:

- Trang chính thức Spring Boot 3.5.x — `https://spring.io/projects/spring-boot` (ngày truy cập sẽ ghi cụ thể).
- Trang chính thức React 18 — `https://react.dev`.
- Tài liệu MySQL 8.x — `https://dev.mysql.com/doc`.
- Tài liệu Docker — `https://docs.docker.com`.
- Tài liệu OpenAI Chat Completions — `https://platform.openai.com/docs/api-reference/chat`.
- Tài liệu Tailwind CSS v4 — `https://tailwindcss.com/docs`.
- Tài liệu Vite — `https://vite.dev/guide`.
- Tài liệu Recharts — `https://recharts.org`.
- Bài báo gốc về RFM: Hughes, A. M. (1994), *Strategic Database Marketing* — `[CẦN KIỂM TRA: nhà xuất bản, nơi xuất bản, số trang]`.
- Bài báo về chỉ số MAE/RMSE/MAPE trong đánh giá dự báo — `[CẦN KIỂM TRA: tên bài, tạp chí, tập, số, trang, năm]`.
- Booch/Rumbaugh/Jacobson về UML — `[CẦN KIỂM TRA: tên sách, nhà xuất bản, năm]`.

---

## 16. Ghi chú chuyển giao sang Giai đoạn 1

Những điểm **bắt buộc** phải phản ánh đúng trong dàn ý:

1. **Chương 2** chỉ được viết về: Java 21, Spring Boot 3.5.3, REST, JPA/Hibernate, MySQL, React 18, Vite 5, Tailwind 4, Recharts, Docker, Render, Vercel, PBKDF2 + opaque token + interceptor, PlantUML/Mermaid cho UML, RFM/churn/demand/recommendation/forecast **bằng Java thuần**, chatbox luật + LLM OpenAI. **Không** JWT, **không** Spring Security, **không** H2, **không** Python/ML.
2. **Chương 3** phần Use Case chỉ có **2 tác nhân** (Khách hàng, Quản trị viên) cộng tác nhân phụ **Khách chưa đăng nhập** và **hệ thống OpenAI** (tác nhân ngoài, tuỳ chọn). Ba mục shipper / liên hệ / doanh thu theo tháng phải xử lý theo bảng ở mục 13.
3. **Chương 4** mục Kiểm thử: chỉ 16 unit test có thật; các trường hợp khác để `[CẦN CHẠY KIỂM THỬ]`. Mục hạn chế phải nêu: 6 endpoint 404, mã chết, không có gateway thanh toán, không hoàn kho, không giới hạn voucher theo người, dữ liệu mẫu không phải dữ liệu thật.
4. **Ảnh chụp giao diện**: không tự chụp được → phải để khung `[CHÈN ẢNH: …]` và gom danh sách vào `docs/thesis/screenshots_needed.md` (Giai đoạn 4–5).
5. **Số trang**: chưa có căn cứ nào để ước lượng ngoài bố cục đã chốt; phân bổ sẽ chốt ở `01_outline.md`.

---

*Hết Giai đoạn 0. Chờ chỉ đạo Giai đoạn 1.*
