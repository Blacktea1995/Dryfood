package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.exception.ForbiddenException;
import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.PaymentStatus;
import com.evomap.dryfood.model.OrderItem;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.Product;
import com.evomap.dryfood.model.VoucherUsage;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.repository.OrderStatusHistoryRepository;
import com.evomap.dryfood.repository.ProductRepository;
import com.evomap.dryfood.repository.VoucherRepository;
import com.evomap.dryfood.repository.VoucherUsageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Huy don hang va hoan tat cac hieu ung phu (chuc nang 1, dung chung cho tac vu
 * het han chuyen khoan cua chuc nang 4).
 *
 * <p>Chi mot cho duy nhat duoc phep huy don, de moi duong vao (khach tu huy, nhan
 * vien huy, tac vu dinh ky) deu hoan kho va hoan luot voucher giong het nhau.
 * Neu moi noi tu lam thi se co duong quen hoan kho — ton kho that bi lech ma khong
 * ai phat hien.
 */
@Service
public class OrderCancellationService {

    /**
     * Trang thai con huy duoc: nhom "chua bat dau giao".
     *
     * <p>Khai bao o MOT cho duy nhat theo yeu cau. Tu {@link Order.Status#SHIPPING}
     * tro di nghia la hang da roi kho, huy se gay thiet hai that cho cua hang.
     */
    private static final List<Order.Status> CANCELLABLE = List.of(
            Order.Status.PENDING,
            Order.Status.CONFIRMED);

    /** Ly do huy hop le do khach chon. */
    public static final List<String> CUSTOMER_REASONS = List.of(
            "Đổi ý, không muốn mua nữa",
            "Đặt nhầm sản phẩm",
            "Tìm được giá tốt hơn ở nơi khác",
            "Thay đổi địa chỉ hoặc thời gian nhận hàng");

    /** Nhan hien thi cua ly do "khac" — bat buoc nhap ghi chu. */
    public static final String REASON_OTHER = "Lý do khác";

    /** Gioi han do dai ghi chu ly do, theo yeu cau nghiep vu. */
    public static final int NOTE_MAX_LENGTH = 200;

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final ProductRepository productRepository;
    private final VoucherRepository voucherRepository;
    private final VoucherUsageRepository voucherUsageRepository;

    public OrderCancellationService(OrderRepository orderRepository,
                                    OrderStatusHistoryRepository historyRepository,
                                    ProductRepository productRepository,
                                    VoucherRepository voucherRepository,
                                    VoucherUsageRepository voucherUsageRepository) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.productRepository = productRepository;
        this.voucherRepository = voucherRepository;
        this.voucherUsageRepository = voucherUsageRepository;
    }

    /** Trang thai hien tai co cho khach huy khong. */
    public static boolean canCustomerCancel(Order order) {
        return CANCELLABLE.contains(order.getStatus());
    }

    /** Danh sach trang thai cho phep huy (de giao dien biet khi nao hien nut). */
    public static List<Order.Status> cancellableStatuses() {
        return CANCELLABLE;
    }

    /**
     * Khach tu huy don cua minh.
     *
     * @param orderId    don can huy
     * @param customerId khach dang dang nhap, lay tu token
     * @param reason     ly do chon tu danh sach
     * @param note       ghi chu them, bat buoc khi chon "Ly do khac"
     */
    @Transactional
    public Order cancelByCustomer(Long orderId, Long customerId, String reason, String note) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id=" + orderId));

        if (customerId == null || order.getCustomer() == null
                || !customerId.equals(order.getCustomer().getId())) {
            throw new ForbiddenException("Bạn không phải chủ đơn hàng này.");
        }

        String reasonText = validateReason(reason, note);
        return doCancel(order, reasonText, OrderStatusHistory.Actor.CUSTOMER, null, true);
    }

    /**
     * Huy don do tac vu dinh ky (don chuyen khoan qua han chua thanh toan).
     *
     * <p>Chi huy khi don con huy duoc; don da sang dang giao thi bo qua va tra ve
     * null, de tac vu khong pha vo mot don dang tren duong giao.
     */
    @Transactional
    public Order cancelExpiredTransfer(Order order) {
        if (!canCustomerCancel(order)) {
            return null;
        }
        if (order.effectivePaymentStatus() == PaymentStatus.PAID) {
            return null;
        }
        return doCancel(order,
                "Tự động hủy: quá hạn thanh toán chuyển khoản",
                OrderStatusHistory.Actor.SYSTEM, "Hệ thống", true);
    }

    /**
     * Nhan vien huy don tren trang quan ly don.
     *
     * <p>Khac khach: nhan vien duoc huy ca don dang giao (vi du khach khong nhan
     * hang, don bi that lac). Rang buoc "chi huy khi chua bat dau giao" chi ap cho
     * khach tu huy, dung theo yeu cau nghiep vu.
     */
    @Transactional
    public Order cancelByStaff(Order order, String reasonText, String staffName) {
        return doCancel(order, reasonText, OrderStatusHistory.Actor.STAFF, staffName, false);
    }

    /**
     * Phan huy dung chung: doi trang thai, hoan kho, hoan luot voucher, ghi lich su.
     *
     * <p>Goi lap lai tren mot don da huy tra ve nguyen trang thai thay vi loi: yeu
     * cau nghiep vu la "huy lap lai phai nhat quan, khong hoan kho hai lan".
     *
     * @param enforceCancellable true = chi cho huy khi don chua bat dau giao (luat
     *                           cua khach); false = nhan vien duoc huy bat ky don
     *                           chua huy
     */
    @Transactional
    public Order doCancel(Order order, String reasonText,
                          OrderStatusHistory.Actor actor, String actorName,
                          boolean enforceCancellable) {
        if (order.getStatus() == Order.Status.CANCELLED) {
            return order;
        }
        if (enforceCancellable && !canCustomerCancel(order)) {
            throw new ConflictException("Đơn hàng đang ở trạng thái " + order.getStatus()
                    + " nên không thể hủy. Chỉ hủy được đơn chưa bắt đầu giao.");
        }

        Order.PaymentStatus paymentStatus = order.effectivePaymentStatus();

        order.setStatus(Order.Status.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelReason(reasonText);
        order.setCancelledBy(actorName);

        // Tien da ve (hoac don da chuyen khoan khach khai la da chuyen) thi phai
        // ghi nhan can hoan tien. KHONG goi API hoan tien that: du an chua co.
        boolean needsRefund = paymentStatus == PaymentStatus.PAID
                || paymentStatus == PaymentStatus.AWAITING_VERIFICATION;
        if (needsRefund) {
            order.setRefundStatus(Order.RefundStatus.PENDING_REVIEW);
        }

        restoreStock(order);
        releaseVoucher(order);

        Order saved = orderRepository.save(order);

        String historyNote = "Hủy đơn: " + reasonText;
        if (needsRefund) {
            historyNote += ". Cần kiểm tra và hoàn tiền cho khách.";
        }
        historyRepository.save(new OrderStatusHistory(
                saved, Order.Status.CANCELLED, historyNote, actor, actorName));
        return saved;
    }

    /** Kiem tra ly do va tra ve chuoi ghi vao don. */
    private static String validateReason(String reason, String note) {
        String trimmedReason = (reason == null) ? null : reason.trim();
        if (trimmedReason == null || trimmedReason.isEmpty()) {
            throw new BadRequestException("Vui lòng chọn lý do hủy đơn.");
        }
        if (trimmedReason.length() > 200) {
            throw new BadRequestException("Lý do hủy tối đa 200 ký tự.");
        }

        String trimmedNote = (note == null) ? null : note.trim();
        if (trimmedNote != null && trimmedNote.length() > NOTE_MAX_LENGTH) {
            throw new BadRequestException("Ghi chú lý do tối đa " + NOTE_MAX_LENGTH + " ký tự.");
        }

        if (REASON_OTHER.equals(trimmedReason)) {
            if (trimmedNote == null || trimmedNote.isEmpty()) {
                throw new BadRequestException("Vui lòng ghi rõ lý do khi chọn \"" + REASON_OTHER + "\".");
            }
            return REASON_OTHER + ": " + trimmedNote;
        }
        // Ly do co san nhung van co ghi chu: ghep lai de khong mat thong tin.
        return (trimmedNote == null || trimmedNote.isEmpty())
                ? trimmedReason
                : trimmedReason + " — " + trimmedNote;
    }

    /** Hoan lai ton kho da tru khi dat hang. */
    private void restoreStock(Order order) {
        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStock(product.getStock() + item.getQuantity());
            productRepository.save(product);
        }
    }

    /**
     * Hoan luot dung voucher cua don.
     *
     * <p>Danh dau luot la khong hieu luc (giu lai vet) va tru lai bo dem tong. Hai
     * viec phai di cung nhau, neu chi tru bo dem thi lan sau khach van bi coi la
     * da dung ma.
     */
    private void releaseVoucher(Order order) {
        List<VoucherUsage> usages = voucherUsageRepository.findByOrderIdAndActiveTrue(order.getId());
        for (VoucherUsage usage : usages) {
            usage.setActive(false);
            usage.setReleasedAt(LocalDateTime.now());
            voucherUsageRepository.save(usage);
            voucherRepository.releaseOneUsage(usage.getVoucherId());
        }
    }
}
