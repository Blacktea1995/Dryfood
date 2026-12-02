package com.evomap.dryfood.repository;

import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.PaymentMethod;
import com.evomap.dryfood.model.Order.PaymentStatus;
import com.evomap.dryfood.model.Order.Status;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.Product;
import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.repository.VoucherRepository;
import com.evomap.dryfood.repository.VoucherUsageRepository;
import com.evomap.dryfood.service.BankTransferService;
import com.evomap.dryfood.service.OrderCancellationService;
import com.evomap.dryfood.service.PaymentExpiryTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra hai truy van phuc vu doi soat va tac vu huy don qua han.
 *
 * <p>Viet test rieng vi day la hai cho de sai am tham nhat: JPQL viet sai ten enum
 * hoac sai dieu kien van bien dich duoc, chi no ra luc chay. Test phai chay that
 * tren H2 moi phat hien.
 */
@DataJpaTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "payment.transfer.expire-minutes=30"
})
class OrderPaymentQueryTest {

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

    private Customer customer;
    private Product product;

    @BeforeEach
    void setUp() {
        customer = customerRepository.save(new Customer("Khach", "q@example.com", "0900000000", "HN"));
        product = productRepository.save(new Product("San pham", "SPQ", "Loai", "hop",
                50_000.0, 100, "Mo ta", null));
    }

    private Order order(PaymentStatus pay, Status status, PaymentMethod method, long backMinutes) {
        Order o = new Order(customer);
        o.setPaymentMethod(method);
        o.setPaymentStatus(pay);
        o.setStatus(status);
        o.setTotalAmount(100_000.0);
        o.setCreatedAt(java.time.LocalDateTime.now().minusMinutes(backMinutes));
        return orderRepository.save(o);
    }

    @Test
    @DisplayName("Lọc theo trạng thái thanh toán chỉ trả về đúng nhóm")
    void filtersByPaymentStatus() {
        order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.TRANSFER, 1);
        order(PaymentStatus.AWAITING_VERIFICATION, Status.PENDING, PaymentMethod.TRANSFER, 2);
        order(PaymentStatus.AWAITING_VERIFICATION, Status.CONFIRMED, PaymentMethod.TRANSFER, 3);
        order(PaymentStatus.PAID, Status.CONFIRMED, PaymentMethod.TRANSFER, 4);

        assertEquals(1, orderRepository.findByPaymentStatusWithItems(PaymentStatus.UNPAID).size());
        assertEquals(2,
                orderRepository.findByPaymentStatusWithItems(PaymentStatus.AWAITING_VERIFICATION).size());
        assertEquals(1, orderRepository.findByPaymentStatusWithItems(PaymentStatus.PAID).size());
    }

    @Test
    @DisplayName("Đơn chờ đối soát xếp cũ nhất trước để nhân viên xử lý theo thứ tự")
    void awaitingVerificationIsOldestFirst() {
        order(PaymentStatus.AWAITING_VERIFICATION, Status.PENDING, PaymentMethod.TRANSFER, 5);
        order(PaymentStatus.AWAITING_VERIFICATION, Status.PENDING, PaymentMethod.TRANSFER, 90);

        List<Order> rows =
                orderRepository.findByPaymentStatusWithItemsOldestFirst(PaymentStatus.AWAITING_VERIFICATION);

        assertEquals(2, rows.size());
        assertTrue(rows.get(0).getCreatedAt().isBefore(rows.get(1).getCreatedAt()));
    }

    @Test
    @DisplayName("Đơn chưa có trạng thái thanh toán (NULL) không làm hỏng bộ lọc")
    void nullPaymentStatusIsNotMatched() {
        Order o = order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.TRANSFER, 1);
        o.setPaymentStatus(null);
        orderRepository.save(o);

        assertTrue(orderRepository.findByPaymentStatusWithItems(PaymentStatus.UNPAID).isEmpty(),
                "NULL khac UNPAID; man hinh doi soat khong nen keo nham don cu");
    }

    @Test
    @DisplayName("Tác vụ hết hạn bỏ qua đơn đã thanh toán, đơn COD và đơn đã hủy")
    void expiryQueryExcludesNonCandidates() {
        order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.TRANSFER, 120);            // duoc huy
        order(PaymentStatus.PAID, Status.PENDING, PaymentMethod.TRANSFER, 120);             // da tra tien
        order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.COD, 120);                // COD
        order(PaymentStatus.UNPAID, Status.CANCELLED, PaymentMethod.TRANSFER, 120);         // da huy
        order(PaymentStatus.UNPAID, Status.DELIVERED, PaymentMethod.TRANSFER, 120);         // da giao
        order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.TRANSFER, 0);             // con moi

        List<Order> expired = orderRepository.findExpiredUnpaidTransfers(
                List.of(PaymentMethod.TRANSFER),
                OrderCancellationService.cancellableStatuses(),
                PaymentStatus.PAID,
                java.time.LocalDateTime.now().minusMinutes(30));

        assertEquals(1, expired.size(), "chi don chuyen khoan chua tra tien, chua giao, qua han");
    }

    @Test
    @DisplayName("Đơn đã khai chuyển khoản vẫn nằm trong diện hết hạn (khai báo không phải bằng chứng)")
    void awaitingVerificationIsStillExpirable() {
        order(PaymentStatus.AWAITING_VERIFICATION, Status.PENDING, PaymentMethod.TRANSFER, 120);

        List<Order> expired = orderRepository.findExpiredUnpaidTransfers(
                List.of(PaymentMethod.TRANSFER),
                OrderCancellationService.cancellableStatuses(),
                PaymentStatus.PAID,
                java.time.LocalDateTime.now().minusMinutes(30));

        assertEquals(1, expired.size());
    }

    @Test
    @DisplayName("Đơn có paymentStatus NULL vẫn bị coi là chưa trả tiền khi quét hết hạn")
    void nullPaymentStatusCountsAsUnpaid() {
        Order o = order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.TRANSFER, 120);
        o.setPaymentStatus(null);
        orderRepository.save(o);

        List<Order> expired = orderRepository.findExpiredUnpaidTransfers(
                List.of(PaymentMethod.TRANSFER),
                OrderCancellationService.cancellableStatuses(),
                PaymentStatus.PAID,
                java.time.LocalDateTime.now().minusMinutes(30));

        assertEquals(1, expired.size(), "don cu chua co truong nay phai duoc quet");
    }

    @Test
    @DisplayName("Cấu hình 0 phút thì tác vụ không hủy gì, dù đơn rất cũ")
    void taskDoesNothingWhenDisabled() {
        order(PaymentStatus.UNPAID, Status.PENDING, PaymentMethod.TRANSFER, 10_000);

        // Mac dinh 0 = TAT. Khong duoc tu huy don cua khach khi chu shop chua bat.
        BankTransferService disabled = new BankTransferService("970436", "0000000001",
                "TEST", "Test Bank", 0);
        assertFalse(disabled.isExpiryEnabled());

        PaymentExpiryTask task = new PaymentExpiryTask(orderRepository,
                new OrderCancellationService(orderRepository, historyRepository, productRepository,
                        voucherRepository, voucherUsageRepository),
                disabled);
        task.cancelExpiredTransfers();

        assertEquals(1, orderRepository.findByPaymentStatusWithItems(PaymentStatus.UNPAID).size(),
                "don phai con nguyen");
    }

    @Test
    @DisplayName("Bật cấu hình thì tác vụ hủy đơn quá hạn và hoàn kho")
    void taskCancelsExpiredWhenEnabled() {
        Order o = new Order(customer);
        o.setPaymentMethod(PaymentMethod.TRANSFER);
        o.setPaymentStatus(PaymentStatus.UNPAID);
        o.setStatus(Status.PENDING);
        o.setCreatedAt(java.time.LocalDateTime.now().minusMinutes(120));
        o.setTotalAmount(50_000.0);
        com.evomap.dryfood.model.OrderItem item = new com.evomap.dryfood.model.OrderItem(product, 2);
        o.addItem(item);
        product.setStock(product.getStock() - 2);
        productRepository.save(product);
        Order saved = orderRepository.save(o);
        int stockBefore = product.getStock();

        BankTransferService enabled = new BankTransferService("970436", "0000000001",
                "TEST", "Test Bank", 30);
        PaymentExpiryTask task = new PaymentExpiryTask(orderRepository,
                new OrderCancellationService(orderRepository, historyRepository, productRepository,
                        voucherRepository, voucherUsageRepository),
                enabled);
        task.cancelExpiredTransfers();

        assertEquals(Status.CANCELLED,
                orderRepository.findById(saved.getId()).orElseThrow().getStatus());
        assertEquals(stockBefore + 2,
                productRepository.findById(product.getId()).orElseThrow().getStock(),
                "huy don phai hoan kho");
    }
}
