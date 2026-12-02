package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.exception.ForbiddenException;
import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.PaymentMethod;
import com.evomap.dryfood.model.Order.PaymentStatus;
import com.evomap.dryfood.model.Order.Status;
import com.evomap.dryfood.model.OrderItem;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.Product;
import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.model.VoucherUsage;
import com.evomap.dryfood.repository.CustomerRepository;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.repository.OrderStatusHistoryRepository;
import com.evomap.dryfood.repository.ProductRepository;
import com.evomap.dryfood.repository.ShipperLocationRepository;
import com.evomap.dryfood.repository.VoucherRepository;
import com.evomap.dryfood.repository.VoucherUsageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra luong thanh toan chuyen khoan va huy don tren co so du lieu that (H2).
 *
 * <p>Trong tam la RANH GIOI QUYEN, vi day la cho de sai nhat: khach chi duoc khai
 * bao, khong bao gio tu danh dau da thanh toan; nguoi khac khong duoc dung vao don.
 */
@DataJpaTest
@ActiveProfiles("test")
class PaymentAndCancelFlowTest {

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private OrderStatusHistoryRepository historyRepository;
    @Autowired
    private VoucherRepository voucherRepository;
    @Autowired
    private VoucherUsageRepository voucherUsageRepository;
    @Autowired
    private ShipperLocationRepository shipperLocationRepository;

    private PaymentService paymentService;
    private OrderCancellationService cancellationService;

    private Customer owner;
    private Customer stranger;
    private Product product;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(orderRepository, historyRepository);
        cancellationService = new OrderCancellationService(orderRepository, historyRepository,
                productRepository, voucherRepository, voucherUsageRepository);

        owner = customerRepository.save(new Customer("Chu Don", "owner@example.com", "0901111111", "Hanoi"));
        stranger = customerRepository.save(new Customer("Nguoi Khac", "other@example.com", "0902222222", "Hue"));
        product = productRepository.save(new Product("Hat dieu", "SP010", "Hat", "hop",
                100_000.0, 20, "Mo ta", null));
    }

    /** Don chuyen khoan chua thanh toan, da tru kho 3 san pham. */
    private Order bankOrder(Customer c) {
        Order order = new Order(c);
        order.addItem(new OrderItem(product, 3));
        order.setTotalAmount(300_000.0);
        order.setPaymentMethod(PaymentMethod.TRANSFER);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        product.setStock(product.getStock() - 3);
        productRepository.save(product);
        return orderRepository.save(order);
    }

    // ===================== Khai báo chuyển khoản =====================

    @Test
    @DisplayName("Khách khai đã chuyển: sang AWAITING_VERIFICATION, KHÔNG phải PAID")
    void claimMovesToAwaitingVerificationNotPaid() {
        Order order = bankOrder(owner);

        Order after = paymentService.claimTransferred(order.getId(), owner.getId());

        assertEquals(PaymentStatus.AWAITING_VERIFICATION, after.getPaymentStatus());
        assertFalse(after.isPaid(), "khách không bao giờ tự đánh dấu đã thanh toán");
        assertNotNull(after.getPaymentClaimedAt());
        assertNull(after.getPaidAt());
    }

    @Test
    @DisplayName("Khách bấm khai báo hai lần không lỗi và không ghi lịch sử trùng")
    void claimIsIdempotent() {
        Order order = bankOrder(owner);
        paymentService.claimTransferred(order.getId(), owner.getId());
        long afterFirst = historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()).size();

        Order second = paymentService.claimTransferred(order.getId(), owner.getId());

        assertEquals(PaymentStatus.AWAITING_VERIFICATION, second.getPaymentStatus());
        assertEquals(afterFirst, historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()).size(),
                "không được sinh thêm dòng lịch sử khi khai báo lại");
    }

    @Test
    @DisplayName("Người khác không khai báo được cho đơn không phải của mình")
    void strangerCannotClaim() {
        Order order = bankOrder(owner);
        ForbiddenException ex = assertThrows(ForbiddenException.class,
                () -> paymentService.claimTransferred(order.getId(), stranger.getId()));
        assertTrue(ex.getMessage().contains("không phải chủ đơn"));
    }

    @Test
    @DisplayName("Đơn COD không có bước khai báo chuyển khoản")
    void codOrderCannotClaim() {
        Order order = bankOrder(owner);
        order.setPaymentMethod(PaymentMethod.COD);
        orderRepository.save(order);

        assertThrows(BadRequestException.class,
                () -> paymentService.claimTransferred(order.getId(), owner.getId()));
    }

    @Test
    @DisplayName("Đơn đã hủy không khai báo được")
    void cancelledOrderCannotClaim() {
        Order order = bankOrder(owner);
        order.setStatus(Status.CANCELLED);
        orderRepository.save(order);

        assertThrows(ConflictException.class,
                () -> paymentService.claimTransferred(order.getId(), owner.getId()));
    }

    @Test
    @DisplayName("Đơn đã thanh toán rồi thì không khai báo lại")
    void alreadyPaidCannotClaim() {
        Order order = bankOrder(owner);
        order.setPaymentStatus(PaymentStatus.PAID);
        orderRepository.save(order);

        assertThrows(ConflictException.class,
                () -> paymentService.claimTransferred(order.getId(), owner.getId()));
    }

    // ===================== Nhân viên đối soát =====================

    @Test
    @DisplayName("Nhân viên xác nhận: PAID + ghi người xác nhận + thời điểm")
    void staffConfirmMarksPaid() {
        Order order = bankOrder(owner);
        paymentService.claimTransferred(order.getId(), owner.getId());

        Order after = paymentService.confirmPaid(order.getId(), "Tran Nhan Vien", "Đã thấy trong sao kê");

        assertEquals(PaymentStatus.PAID, after.getPaymentStatus());
        assertNotNull(after.getPaidAt());
        assertEquals("Tran Nhan Vien", after.getPaidBy());
        assertTrue(after.getPaymentNote().contains("sao kê".substring(0, 3)));

        // Lịch sử phải ghi cả người thực hiện để đối soát nội bộ.
        List<OrderStatusHistory> rows = historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId());
        boolean staffRow = rows.stream().anyMatch(r ->
                r.getActorType() == OrderStatusHistory.Actor.STAFF && "Tran Nhan Vien".equals(r.getActorName()));
        assertTrue(staffRow, "phải có dòng lịch sử của nhân viên");
    }

    @Test
    @DisplayName("Xác nhận hai lần không lỗi, không đổi mốc thời gian đã ghi")
    void confirmTwiceKeepsFirstTimestamp() {
        Order order = bankOrder(owner);
        Order first = paymentService.confirmPaid(order.getId(), "Nhan Vien A", null);
        Order second = paymentService.confirmPaid(order.getId(), "Nhan Vien B", null);

        assertEquals(PaymentStatus.PAID, second.getPaymentStatus());
        assertEquals(first.getPaidAt(), second.getPaidAt());
        assertEquals("Nhan Vien A", second.getPaidBy());
    }

    @Test
    @DisplayName("'Chưa nhận được' đưa đơn về UNPAID và ghi lý do")
    void rejectReturnsToUnpaid() {
        Order order = bankOrder(owner);
        paymentService.claimTransferred(order.getId(), owner.getId());

        Order after = paymentService.rejectClaim(order.getId(), "Nhan Vien A", "Không thấy khoản tiền nào");

        assertEquals(PaymentStatus.UNPAID, after.getPaymentStatus());
        assertNull(after.getPaymentClaimedAt());
        assertNotNull(after.getPaymentNote());
        assertNull(after.getPaidAt());
    }

    @Test
    @DisplayName("'Chưa nhận được' bắt buộc có lý do")
    void rejectRequiresReason() {
        Order order = bankOrder(owner);
        paymentService.claimTransferred(order.getId(), owner.getId());
        assertThrows(BadRequestException.class,
                () -> paymentService.rejectClaim(order.getId(), "Nhan Vien A", "   "));
    }

    @Test
    @DisplayName("Đơn đã hủy không xác nhận được đã nhận tiền")
    void cannotConfirmCancelledOrder() {
        Order order = bankOrder(owner);
        order.setStatus(Status.CANCELLED);
        orderRepository.save(order);

        assertThrows(ConflictException.class,
                () -> paymentService.confirmPaid(order.getId(), "Nhan Vien A", null));
    }

    @Test
    @DisplayName("Không tìm thấy đơn thì báo 404, không im lặng")
    void unknownOrderIsNotFound() {
        assertThrows(com.evomap.dryfood.exception.NotFoundException.class,
                () -> paymentService.confirmPaid(999_999L, "Nhan Vien A", null));
    }

    // ===================== Hủy đơn =====================

    @Test
    @DisplayName("Hủy đơn hợp lệ: hoàn kho đúng số lượng, ghi lý do và người hủy")
    void cancelRestoresStock() {
        Order order = bankOrder(owner);
        int stockBefore = product.getStock();

        Order after = cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(0), null);

        assertEquals(Status.CANCELLED, after.getStatus());
        assertEquals(stockBefore + 3, productRepository.findById(product.getId()).orElseThrow().getStock());
        assertNotNull(after.getCancelledAt());
        assertNotNull(after.getCancelReason());
    }

    @Test
    @DisplayName("Hủy hai lần: nhất quán, KHÔNG hoàn kho hai lần")
    void cancelTwiceDoesNotDoubleRestock() {
        Order order = bankOrder(owner);
        cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(0), null);
        int stockAfterFirst = productRepository.findById(product.getId()).orElseThrow().getStock();

        Order second = cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(0), null);

        assertEquals(Status.CANCELLED, second.getStatus());
        assertEquals(stockAfterFirst, productRepository.findById(product.getId()).orElseThrow().getStock());
    }

    @Test
    @DisplayName("Đơn đang giao thì khách không hủy được (409)")
    void cannotCancelShippingOrder() {
        Order order = bankOrder(owner);
        order.setStatus(Status.SHIPPING);
        orderRepository.save(order);

        assertThrows(ConflictException.class,
                () -> cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                        OrderCancellationService.CUSTOMER_REASONS.get(0), null));
    }

    @Test
    @DisplayName("Người khác không hủy được đơn của chủ đơn (403)")
    void strangerCannotCancel() {
        Order order = bankOrder(owner);
        assertThrows(ForbiddenException.class,
                () -> cancellationService.cancelByCustomer(order.getId(), stranger.getId(),
                        OrderCancellationService.CUSTOMER_REASONS.get(0), null));
    }

    @Test
    @DisplayName("Hủy phải chọn lý do; chọn 'Lý do khác' thì phải ghi rõ")
    void cancelRequiresReason() {
        Order order = bankOrder(owner);
        assertThrows(BadRequestException.class,
                () -> cancellationService.cancelByCustomer(order.getId(), owner.getId(), null, null));
        assertThrows(BadRequestException.class,
                () -> cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                        OrderCancellationService.REASON_OTHER, "  "));
    }

    @Test
    @DisplayName("Ghi chú lý do quá 200 ký tự bị từ chối")
    void noteTooLongIsRejected() {
        Order order = bankOrder(owner);
        String longNote = "x".repeat(201);
        assertThrows(BadRequestException.class,
                () -> cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                        OrderCancellationService.REASON_OTHER, longNote));
    }

    @Test
    @DisplayName("Đơn chuyển khoản đã khai báo: hủy xong phải chờ xem xét hoàn tiền")
    void cancelAwaitingVerificationNeedsRefund() {
        Order order = bankOrder(owner);
        paymentService.claimTransferred(order.getId(), owner.getId());

        Order after = cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(1), null);

        assertEquals(Status.CANCELLED, after.getStatus());
        assertEquals(Order.RefundStatus.PENDING_REVIEW, after.getRefundStatus());
    }

    @Test
    @DisplayName("Đơn chưa thu tiền: hủy bình thường, không cần hoàn tiền")
    void cancelUnpaidNeedsNoRefund() {
        Order order = bankOrder(owner);
        Order after = cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(0), null);
        assertNull(after.getRefundStatus());
    }

    @Test
    @DisplayName("Hủy đơn hoàn lại lượt voucher và bộ đếm tổng")
    void cancelReleasesVoucherUsage() {
        Voucher voucher = new Voucher();
        voucher.setCode("GIAM50");
        voucher.setName("Giảm 50k");
        voucher.setType(Voucher.Type.AMOUNT);
        voucher.setValue(50_000.0);
        voucher.setMinOrder(0.0);
        voucher.setQuantity(10);
        voucher.setUsedCount(1);
        voucher.setActive(true);
        voucher.setAudience(Voucher.Audience.ALL);
        voucher.setStartDate(LocalDate.now().minusDays(1));
        voucher.setEndDate(LocalDate.now().plusDays(10));
        Voucher saved = voucherRepository.save(voucher);

        Order order = bankOrder(owner);
        VoucherUsage usage = voucherUsageRepository.save(new VoucherUsage(
                saved.getId(), owner.getId(), order.getId(), saved.getCode(), 50_000.0));

        cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(0), null);

        VoucherUsage after = voucherUsageRepository.findById(usage.getId()).orElseThrow();
        assertFalse(after.getActive(), "lượt dùng phải bị vô hiệu");
        assertNotNull(after.getReleasedAt());
        assertEquals(0, voucherRepository.findById(saved.getId()).orElseThrow().getUsedCount(),
                "bộ đếm tổng phải được trả lại");
    }

    @Test
    @DisplayName("Nhân viên được hủy đơn đang giao, khách thì không")
    void staffCanCancelShippingOrder() {
        Order order = bankOrder(owner);
        order.setStatus(Status.SHIPPING);
        orderRepository.save(order);

        Order after = cancellationService.cancelByStaff(order, "Khách không nhận hàng", "Nhan Vien B");

        assertEquals(Status.CANCELLED, after.getStatus());
        assertEquals("Nhan Vien B", after.getCancelledBy());
    }

    @Test
    @DisplayName("Cờ canCancel mà giao diện dùng khớp đúng luật hủy của server")
    void canCancelFlagMatchesServerRule() {
        Order pending = bankOrder(owner);
        assertTrue(pending.isCanCancel(), "don cho xac nhan phai huy duoc");

        // Da sang dang giao: co phai tat ngay, neu khong giao dien van hien nut
        // va khach bam vao chi nhan 409.
        pending.setStatus(Status.SHIPPING);
        orderRepository.save(pending);
        assertFalse(pending.isCanCancel());

        pending.setStatus(Status.CANCELLED);
        assertFalse(pending.isCanCancel());

        for (Status st : OrderCancellationService.cancellableStatuses()) {
            Order o = new Order(owner);
            o.setStatus(st);
            assertTrue(o.isCanCancel(), "trang thai " + st + " nam trong danh sach huy duoc");
        }
    }

    @Test
    @DisplayName("Đơn đã hủy không chuyển tiếp được sang trạng thái giao hàng")
    void cancelledOrderCannotMoveToShipping() {
        Order order = bankOrder(owner);
        Order cancelled = cancellationService.cancelByCustomer(order.getId(), owner.getId(),
                OrderCancellationService.CUSTOMER_REASONS.get(0), null);
        assertEquals(Status.CANCELLED, cancelled.getStatus());

        OrderService orderService = new OrderService(orderRepository, customerRepository,
                productRepository, historyRepository, voucherRepository, voucherUsageRepository,
                null, null, cancellationService,
                new TrackingService(shipperLocationRepository,
                        new GeocodingService(false, "", "", 1),
                        new RouteService(false, "", 1, 0),
                        "", "", "Cua hang test", false, 0),
                null);

        // Yeu cau nghiep vu: "don da huy khong chuyen sang trang thai giao hang duoc".
        ConflictException ex = assertThrows(ConflictException.class, () ->
                orderService.applyStatus(cancelled, Status.SHIPPING, "Giao hang", 
                        OrderStatusHistory.Actor.STAFF, "Nhan vien"));
        assertEquals(Status.CANCELLED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
        assertTrue(ex.getMessage().contains("da huy") || ex.getMessage().contains("đã hủy"),
                "thong bao phai noi ro don da huy, thuc te: " + ex.getMessage());
    }

    @Test
    @DisplayName("Trạng thái cho phép khách hủy chỉ là chờ xác nhận và đã xác nhận")
    void cancellableStatusesAreDeclaredOnce() {
        assertEquals(List.of(Status.PENDING, Status.CONFIRMED),
                OrderCancellationService.cancellableStatuses());
    }
}
