package com.evomap.dryfood.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Order {

    public enum Status {
        PENDING, CONFIRMED, SHIPPING, DELIVERED, CANCELLED
    }

    /**
     * Phuong thuc thanh toan.
     *
     * <p>Chi mot gia tri {@code TRANSFER} cho chuyen khoan. Da tung co y dinh them
     * {@code BANK_TRANSFER} cho rieng ma QR, nhung hai gia tri cung nghia se lam
     * du lieu bi tach doi va moi truy van phai nho xu ly ca hai. Ma QR chi la cach
     * trinh bay cua cung mot phuong thuc, nen giu mot gia tri.
     */
    public enum PaymentMethod {
        COD,        // Giao hang thu tien
        TRANSFER    // Chuyen khoan ngan hang (co ma QR khi da cau hinh)
    }

    /**
     * Trang thai thanh toan cua don.
     *
     * <p>Chi don chuyen khoan moi co y nghia dang ky; don COD luon la
     * {@link #UNPAID} cho den khi giao xong va duoc danh dau da thu tien.
     *
     * <p>Quy tac bat buoc: KHACH KHONG BAO GIO tu chuyen duoc sang {@link #PAID}.
     * Nut "Toi da chuyen khoan" cua khach chi doi sang
     * {@link #AWAITING_VERIFICATION} — he thong chua co webhook ngan hang nen chi
     * nhan vien doi soat sao ke moi xac nhan duoc tien da ve.
     */
    public enum PaymentStatus {
        /** Chua thu duoc tien. */
        UNPAID,
        /** Khach khai da chuyen; cho nhan vien doi soat sao ke. */
        AWAITING_VERIFICATION,
        /** Nhan vien da xac nhan tien ve (hoac COD da thu tien). */
        PAID
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String orderCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Column(nullable = false)
    private Double totalAmount = 0.0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(length = 255)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod paymentMethod = PaymentMethod.COD;

    /** So tien da giam bang voucher (hoac 0). */
    @Column(nullable = false)
    private Double discountAmount = 0.0;

    /** Ap dung voucher (neu co). */
    @Column(length = 40)
    private String voucherCode;

    // ===== Vết thanh toán (chức năng 4: QR chuyển khoản) =====
    // Nullable hết: đơn cũ không có dữ liệu, và ddl-auto=update không thêm được
    // cột NOT NULL vào bảng đã có dòng.

    /** Trạng thái thanh toán. Null = đơn cũ, hiểu là chưa thu tiền. */
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", length = 30)
    private PaymentStatus paymentStatus;

    /** Khách bấm "Tôi đã chuyển khoản" lúc nào (chỉ là khai báo của khách). */
    @Column(name = "payment_claimed_at")
    private LocalDateTime paymentClaimedAt;

    /** Nhân viên xác nhận đã nhận tiền lúc nào. */
    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    /** Tên nhân viên xác nhận (không lưu email/id để tránh lộ dữ liệu). */
    @Column(name = "paid_by", length = 120)
    private String paidBy;

    /** Ghi chú đối soát, ví dụ lý do "Chưa nhận được". */
    @Column(name = "payment_note", length = 500)
    private String paymentNote;

    /**
     * Khóa lạc quan: hai người cùng đổi trạng thái một đơn (khách hủy, nhân viên
     * xác nhận thanh toán) sẽ nhận lỗi thay vì ghi đè lên nhau.
     */
    @Version
    @Column(name = "version")
    private Long version;

    // ===== Theo dõi đơn trên bản đồ (chức năng 3) =====
    // Nullable hết: đơn cũ không có, và geocode có thể thất bại (địa chỉ Việt Nam
    // hay mơ hồ). Không có toạ độ thì giao diện ẩn bản đồ và chỉ hiện dòng thời
    // gian — KHÔNG bịa một điểm giao cho đủ.

    /** Địa chỉ giao hàng chụp lại lúc đặt, để sau này khách đổi địa chỉ không làm lệch đơn cũ. */
    @Column(name = "delivery_address", length = 500)
    private String deliveryAddress;

    /** Vĩ độ điểm giao (-90..90). Null = chưa xác định được. */
    @Column(name = "delivery_lat")
    private Double deliveryLat;

    /** Kinh độ điểm giao (-180..180). Null = chưa xác định được. */
    @Column(name = "delivery_lng")
    private Double deliveryLng;

    // ===== Quá trình giao hàng mô phỏng (yêu cầu nâng cấp) =====
    // Tất cả đều nullable và KHÔNG có giá trị mặc định trong mã: đơn tạo trước
    // khi có chức năng này không có dữ liệu giao hàng, và ddl-auto=update không
    // thể thêm cột NOT NULL vào bảng đã có dòng. Đơn cũ vì vậy vẫn đọc được.

    /**
     * Địa chỉ kho lấy hàng, chụp lại lúc xác nhận đơn.
     *
     * <p>Chụp lại chứ không đọc cấu hình mỗi lần hiển thị: nếu cửa hàng đổi kho,
     * đơn cũ vẫn phải kể đúng nó đã đi từ đâu.
     */
    @Column(name = "warehouse_address", length = 500)
    private String warehouseAddress;

    /** Khoảng cách đường đi thật (km). Null = chưa tính được. */
    @Column(name = "distance_km")
    private Double distanceKm;

    /** Thời gian giao dự kiến (phút): chuẩn bị + đi đường. Null = chưa tính được. */
    @Column(name = "estimated_delivery_minutes")
    private Integer estimatedDeliveryMinutes;

    /**
     * Mốc hệ thống phải tự chuyển đơn sang "Đã giao".
     *
     * <p>Đây là dữ liệu bền trong DB chứ không phải bộ đếm trong bộ nhớ: nhờ nó mà
     * tiến trình nền tắt/bật lại vẫn biết đơn nào đã tới hạn, và không phụ thuộc
     * vào việc trình duyệt của khách có đang mở hay không.
     */
    @Column(name = "estimated_delivery_at")
    private LocalDateTime estimatedDeliveryAt;

    /** Nhân viên bấm xác nhận đơn lúc nào. Null = chưa xác nhận. */
    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    /** Đơn bắt đầu được giao lúc nào. Null = chưa giao. */
    @Column(name = "shipping_started_at")
    private LocalDateTime shippingStartedAt;

    /** Đơn giao xong lúc nào. Null = chưa giao xong. */
    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    /**
     * Nguồn của con số khoảng cách, để giao diện nói thật về độ tin cậy.
     *
     * <p>{@code ROUTE} = quãng đường thật từ dịch vụ dẫn đường; {@code STRAIGHT} =
     * đường chim bay khi dịch vụ dẫn đường không dùng được; {@code FALLBACK} =
     * không có toạ độ nên dùng thời gian mặc định của cấu hình. Không bao giờ ghi
     * một con số mà không nói nó đến từ đâu.
     */
    @Column(name = "estimate_source", length = 20)
    private String estimateSource;

    // ===== Vết hủy đơn (chức năng 1) =====

    /** Trạng thái hoàn tiền sau khi hủy đơn đã thu tiền. Null = không cần hoàn. */
    public enum RefundStatus {
        /** Cần nhân viên kiểm tra và liên hệ hoàn tiền cho khách. */
        PENDING_REVIEW,
        /** Nhân viên xác nhận đã hoàn tiền xong. */
        REFUNDED
    }

    /** Hủy đơn lúc nào. */
    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    /**
     * Ai hủy đơn.
     *
     * <p>Lưu tên hiển thị, không lưu email: đây là dữ liệu hiện cho khách xem, và
     * tên nhân viên đã đủ để đối soát nội bộ.
     */
    @Column(name = "cancelled_by", length = 120)
    private String cancelledBy;

    /** Lý do hủy đơn (kèm ghi chú nếu khách nhập). */
    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    /** Tình trạng hoàn tiền; null nghĩa là không phải hoàn. */
    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", length = 30)
    private RefundStatus refundStatus;

    // ===== Vết đồng ý chính sách đổi trả =====
    // Ba cột đều nullable: đơn tạo trước chức năng này không có dữ liệu, và
    // ddl-auto=update không thể thêm cột NOT NULL vào bảng đã có dòng.

    /** Khách đã tick đồng ý chính sách đổi trả trước khi đặt hàng. Null = đơn cũ / chưa ghi nhận. */
    @Column(name = "return_policy_accepted")
    private Boolean returnPolicyAccepted;

    /** Phiên bản chính sách khách đã đọc, lấy từ cấu hình lúc đặt hàng. */
    @Column(name = "return_policy_version", length = 40)
    private String returnPolicyVersion;

    /** Thời điểm khách xác nhận. */
    @Column(name = "return_policy_accepted_at")
    private LocalDateTime returnPolicyAcceptedAt;

    public Order() {
    }

    public Order(Customer customer) {
        this.customer = customer;
        this.orderCode = generateCode();
    }

    private static String generateCode() {
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        int suffix = (int) (Math.random() * 1000);
        return "DH" + ts + String.format("%03d", suffix);
    }

    public void addItem(OrderItem item) {
        item.setOrder(this);
        items.add(item);
        totalAmount += item.getSubtotal();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public void setOrderCode(String orderCode) {
        this.orderCode = orderCode;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items;
    }

    public Double getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(Double totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(Double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public String getVoucherCode() {
        return voucherCode;
    }

    public void setVoucherCode(String voucherCode) {
        this.voucherCode = voucherCode;
    }

    public Boolean getReturnPolicyAccepted() {
        return returnPolicyAccepted;
    }

    public void setReturnPolicyAccepted(Boolean returnPolicyAccepted) {
        this.returnPolicyAccepted = returnPolicyAccepted;
    }

    public String getReturnPolicyVersion() {
        return returnPolicyVersion;
    }

    public void setReturnPolicyVersion(String returnPolicyVersion) {
        this.returnPolicyVersion = returnPolicyVersion;
    }

    public LocalDateTime getReturnPolicyAcceptedAt() {
        return returnPolicyAcceptedAt;
    }

    public void setReturnPolicyAcceptedAt(LocalDateTime returnPolicyAcceptedAt) {
        this.returnPolicyAcceptedAt = returnPolicyAcceptedAt;
    }

    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public LocalDateTime getPaymentClaimedAt() {
        return paymentClaimedAt;
    }

    public void setPaymentClaimedAt(LocalDateTime paymentClaimedAt) {
        this.paymentClaimedAt = paymentClaimedAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public String getPaidBy() {
        return paidBy;
    }

    public void setPaidBy(String paidBy) {
        this.paidBy = paidBy;
    }

    public String getPaymentNote() {
        return paymentNote;
    }

    public void setPaymentNote(String paymentNote) {
        this.paymentNote = paymentNote;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    /**
     * Trang thai thanh toan hieu dung, ke ca don cu chua co gia tri.
     *
     * <p>Doc thang truong se tra null cho don tao truoc chuc nang nay, buoc moi
     * noi goi phai tu kiem tra null. Gom ve mot cho de khong ai quen.
     */
    public PaymentStatus effectivePaymentStatus() {
        return paymentStatus == null ? PaymentStatus.UNPAID : paymentStatus;
    }

    /** Don da thu duoc tien chua. */
    public boolean isPaid() {
        return effectivePaymentStatus() == PaymentStatus.PAID;
    }

    /**
     * Khach con tu huy duoc don nay khong.
     *
     * <p>Chi de giao dien biet khi nao hien nut. Luat that van nam o
     * {@code OrderCancellationService}, noi se tu choi neu goi sai — truong nay
     * khong thay the viec kiem tra o server, chi tranh cho khach bam vao mot nut
     * chac chan bi tu choi.
     *
     * <p>Co y KHONG dat ten kieu {@code getCanCancel}: Jackson se doi thanh
     * {@code canCancel}, trong khi {@code isCanCancel} cho ra dung ten do.
     */
    @Transient
    public boolean isCanCancel() {
        return status == Status.PENDING || status == Status.CONFIRMED;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public Double getDeliveryLat() {
        return deliveryLat;
    }

    public void setDeliveryLat(Double deliveryLat) {
        this.deliveryLat = deliveryLat;
    }

    public Double getDeliveryLng() {
        return deliveryLng;
    }

    public void setDeliveryLng(Double deliveryLng) {
        this.deliveryLng = deliveryLng;
    }

    /** Don da co toa do diem giao chua (du ca hai truc). */
    @Transient
    public boolean hasDeliveryPoint() {
        return deliveryLat != null && deliveryLng != null;
    }

    public String getWarehouseAddress() {
        return warehouseAddress;
    }

    public void setWarehouseAddress(String warehouseAddress) {
        this.warehouseAddress = warehouseAddress;
    }

    public Double getDistanceKm() {
        return distanceKm;
    }

    public void setDistanceKm(Double distanceKm) {
        this.distanceKm = distanceKm;
    }

    public Integer getEstimatedDeliveryMinutes() {
        return estimatedDeliveryMinutes;
    }

    public void setEstimatedDeliveryMinutes(Integer estimatedDeliveryMinutes) {
        this.estimatedDeliveryMinutes = estimatedDeliveryMinutes;
    }

    public LocalDateTime getEstimatedDeliveryAt() {
        return estimatedDeliveryAt;
    }

    public void setEstimatedDeliveryAt(LocalDateTime estimatedDeliveryAt) {
        this.estimatedDeliveryAt = estimatedDeliveryAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }

    public LocalDateTime getShippingStartedAt() {
        return shippingStartedAt;
    }

    public void setShippingStartedAt(LocalDateTime shippingStartedAt) {
        this.shippingStartedAt = shippingStartedAt;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public String getEstimateSource() {
        return estimateSource;
    }

    public void setEstimateSource(String estimateSource) {
        this.estimateSource = estimateSource;
    }

    /**
     * Tỉ lệ quãng đường đã đi, 0..1. Null = không tính được.
     *
     * <p>Tính từ mốc thời gian thật trong DB chứ không từ bộ đếm của trình duyệt,
     * nên hai máy khác nhau mở cùng một đơn sẽ thấy cùng một vị trí xe.
     */
    @Transient
    public Double getDeliveryProgress() {
        if (shippingStartedAt == null || estimatedDeliveryAt == null) {
            return null;
        }
        LocalDateTime done = deliveredAt != null ? deliveredAt : LocalDateTime.now();
        long total = java.time.Duration.between(shippingStartedAt, estimatedDeliveryAt).toSeconds();
        if (total <= 0) {
            return deliveredAt != null ? 1.0 : 0.0;
        }
        long elapsed = java.time.Duration.between(shippingStartedAt, done).toSeconds();
        double ratio = (double) elapsed / (double) total;
        return Math.max(0.0, Math.min(1.0, ratio));
    }

    /** Don dang trong tay don vi giao va da co moc gio de dem nguoc. */
    @Transient
    public boolean isInTransit() {
        return status == Status.SHIPPING && estimatedDeliveryAt != null;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public void setCancelledAt(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public String getCancelledBy() {
        return cancelledBy;
    }

    public void setCancelledBy(String cancelledBy) {
        this.cancelledBy = cancelledBy;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public RefundStatus getRefundStatus() {
        return refundStatus;
    }

    public void setRefundStatus(RefundStatus refundStatus) {
        this.refundStatus = refundStatus;
    }
}
