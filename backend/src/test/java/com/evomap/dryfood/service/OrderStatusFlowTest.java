package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.Status;
import com.evomap.dryfood.model.OrderItem;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.Product;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra luong doi trang thai don hang va viec ghi dong thoi gian.
 *
 * <p>Chay tren H2 trong bo nho (khong can MySQL). Day la nen tang cho ca 5 chuc
 * nang: moi thay doi trang thai phai de lai mot dong lich su co nguoi thuc hien,
 * va don da huy phai la trang thai cuoi.
 */
@DataJpaTest
@ActiveProfiles("test")
class OrderStatusFlowTest {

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

    /** Cau hinh test tat het goi mang ra ngoai: bai test khong duoc phu thuoc Internet. */
    private final GeocodingService geocodingService = new GeocodingService(false, "", "", 1);
    private final RouteService routeService = new RouteService(false, "", 1, 0);

    private OrderService orderService;
    private Product product;
    private Customer customer;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, customerRepository, productRepository,
                historyRepository, voucherRepository, voucherUsageRepository,
                new VoucherSuggestionService(voucherRepository, voucherUsageRepository,
                        new VoucherTierService(orderRepository, 2_000_000, 5, 365)),
                new ReturnPolicyService("2026-01", "7", "dieu kien", "quy trinh"),
                new OrderCancellationService(orderRepository, historyRepository, productRepository,
                        voucherRepository, voucherUsageRepository),
                new TrackingService(shipperLocationRepository, geocodingService, routeService,
                        "", "", "Cua hang test", false, 0),
                null);
        customer = customerRepository.save(new Customer("Nguyen Van A", "a@example.com", "0900000000", "Hanoi"));
        product = productRepository.save(new Product("Yen mach", "SP001", "Ngu coc", "goi",
                100_000.0, 10, "Mo ta", null));
    }

    /** Tao mot don PENDING co san 2 san pham. */
    private Order newOrder() {
        Order order = new Order(customer);
        order.addItem(new OrderItem(product, 2));
        order.setTotalAmount(200_000.0);
        return orderRepository.save(order);
    }

    @Test
    @DisplayName("Doi trang thai sinh dong lich su kem nguoi thuc hien")
    void statusChangeWritesHistoryWithActor() {
        Order order = newOrder();

        orderService.updateStatus(order.getId(), "CONFIRMED", "Da goi xac nhan",
                OrderStatusHistory.Actor.STAFF, "Quan tri vien");

        List<OrderStatusHistory> rows = historyRepository
                .findByOrderIdOrderByCreatedAtAsc(order.getId());
        assertEquals(1, rows.size());
        OrderStatusHistory row = rows.get(0);
        assertEquals(Status.CONFIRMED, row.getStatus());
        assertEquals(OrderStatusHistory.Actor.STAFF, row.getActorType());
        assertEquals("Quan tri vien", row.getActorName());
        assertEquals("Da goi xac nhan", row.getNote());
    }

    @Test
    @DisplayName("Doi sang cung trang thai khong sinh dong lich su rac")
    void sameStatusIsNoop() {
        Order order = newOrder();

        orderService.updateStatus(order.getId(), "PENDING", "khong doi gi",
                OrderStatusHistory.Actor.STAFF, "NV");

        assertTrue(historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()).isEmpty());
    }

    @Test
    @DisplayName("Huy don hoan lai ton kho dung so luong")
    void cancelRestoresStock() {
        Order order = newOrder();
        product.setStock(8);
        productRepository.save(product);

        orderService.updateStatus(order.getId(), "CANCELLED", "Khach doi y",
                OrderStatusHistory.Actor.CUSTOMER, "Nguyen Van A");

        assertEquals(10, productRepository.findById(product.getId()).orElseThrow().getStock());
        assertEquals(Status.CANCELLED, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Don da huy la trang thai cuoi: khong the chuyen sang giao hang")
    void cancelledIsTerminal() {
        Order order = newOrder();
        orderService.updateStatus(order.getId(), "CANCELLED", "Khach huy",
                OrderStatusHistory.Actor.CUSTOMER, "Nguyen Van A");

        assertThrows(ConflictException.class, () ->
                orderService.updateStatus(order.getId(), "SHIPPING", "thu chuyen",
                        OrderStatusHistory.Actor.STAFF, "NV"));
    }

    @Test
    @DisplayName("Trang thai khong hop le bi tu choi, khong lam hong don")
    void rejectsUnknownStatus() {
        Order order = newOrder();

        assertThrows(RuntimeException.class, () ->
                orderService.updateStatus(order.getId(), "KHONG_CO_THAT", null,
                        OrderStatusHistory.Actor.STAFF, "NV"));
        assertEquals(Status.PENDING, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Dong thoi gian cua don cu (chua co lich su) khong bi trong")
    void timelineFallbackForLegacyOrder() {
        Order order = newOrder();

        List<OrderStatusHistory> rows = orderService.timeline(order.getId());

        assertEquals(1, rows.size());
        assertEquals(Status.PENDING, rows.get(0).getStatus());
        assertEquals(OrderStatusHistory.Actor.SYSTEM, rows.get(0).getActorType());
    }

    @Test
    @DisplayName("Doi sang Dang giao bang duong thu cong van co moc gio de tien trinh nen hoan tat")
    void manualShippingStampsEta() {
        Order order = newOrder();

        orderService.updateStatus(order.getId(), "SHIPPING", "Giao hang",
                OrderStatusHistory.Actor.STAFF, "NV");

        Order saved = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(Status.SHIPPING, saved.getStatus());
        assertNotNull(saved.getShippingStartedAt(),
                "Khong co moc bat dau giao thi khong ai biet con bao lau");
        assertNotNull(saved.getEstimatedDeliveryMinutes());
        assertNotNull(saved.getEstimatedDeliveryAt(),
                "Thieu moc gio hen thi vong quet nen bo qua don nay vinh vien");
        assertFalse(saved.getEstimatedDeliveryAt().isBefore(saved.getShippingStartedAt()));
    }

    @Test
    @DisplayName("Moc gio da co khong bi ghi de khi doi trang thai lai")
    void manualStatusKeepsExistingTimestamps() {
        Order order = newOrder();
        order.setShippingStartedAt(java.time.LocalDateTime.of(2026, 1, 2, 8, 0));
        order.setEstimatedDeliveryMinutes(45);
        order.setEstimatedDeliveryAt(java.time.LocalDateTime.of(2026, 1, 2, 8, 45));
        orderRepository.save(order);

        orderService.updateStatus(order.getId(), "SHIPPING", "Giao hang",
                OrderStatusHistory.Actor.STAFF, "NV");

        Order saved = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(java.time.LocalDateTime.of(2026, 1, 2, 8, 0), saved.getShippingStartedAt());
        assertEquals(45, saved.getEstimatedDeliveryMinutes());
        assertEquals(java.time.LocalDateTime.of(2026, 1, 2, 8, 45), saved.getEstimatedDeliveryAt());
    }

    @Test
    @DisplayName("Chuyen sang Da giao ghi nhan thoi diem giao thuc te")
    void deliveredStampsDeliveredAt() {
        Order order = newOrder();
        orderService.updateStatus(order.getId(), "SHIPPING", "Giao hang",
                OrderStatusHistory.Actor.STAFF, "NV");

        orderService.updateStatus(order.getId(), "DELIVERED", "Da giao",
                OrderStatusHistory.Actor.STAFF, "NV");

        Order saved = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(Status.DELIVERED, saved.getStatus());
        assertNotNull(saved.getDeliveredAt());
    }
}
