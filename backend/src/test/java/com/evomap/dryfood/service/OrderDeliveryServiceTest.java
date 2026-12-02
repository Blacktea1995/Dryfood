package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.Status;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.repository.CustomerRepository;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.repository.OrderStatusHistoryRepository;
import com.evomap.dryfood.repository.ShipperLocationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra luong giao hang mo phong (muc 1, 2, 5 cua yeu cau nang cap).
 *
 * <p>Ba dieu de bi lam sai o phan nay:
 * <ol>
 *   <li><b>Xac nhan hai lan</b> sinh hai moc gio khac nhau, va don co the bi day
 *       lai tu dau.</li>
 *   <li><b>Tien trinh nen chay chong</b> sinh hai dong "Da giao" trong lich su —
 *       khach mo dong thoi gian thay don duoc giao hai lan.</li>
 *   <li><b>Khoang cach bia ra</b> khi thieu toa do, de roi hua mot gio giao khong
 *       ai tinh duoc.</li>
 * </ol>
 * Test dung thang service tren H2, khong goi mang: geocode va dinh tuyen deu tat.
 */
@DataJpaTest
@ActiveProfiles("test")
class OrderDeliveryServiceTest {

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private OrderStatusHistoryRepository historyRepository;
    @Autowired
    private ShipperLocationRepository shipperLocationRepository;

    /** Geocode tat: khong goi Nominatim trong test. */
    private final GeocodingService noGeocode = new GeocodingService(false, "", "", 1);
    /** Dinh tuyen tat: khoang cach se la duong thang (STRAIGHT), van tinh duoc. */
    private final RouteService noRoute = new RouteService(false, "", 1, 600);

    private OrderDeliveryService deliveryService;
    private DeliveryEstimateService estimateService;

    private Customer customer;

    @BeforeEach
    void setUp() {
        customer = customerRepository.save(new Customer("Khach Giao", "giao@example.com", "0901111222",
                "1 Le Loi, Quan 1, Ho Chi Minh"));
        // Kho co toa do trong application-test.properties, diem giao co toa do => STRAIGHT.
        estimateService = new DeliveryEstimateService(noGeocode, noRoute,
                "12 Nguyen Van Bao, Go Vap", "10.8271", "106.6886", 5, 27, 5, 30);
        deliveryService = new OrderDeliveryService(orderRepository, historyRepository, estimateService);
    }

    /** Don cho xac nhan, da co diem giao de tinh duoc khoang cach. */
    private Order pendingOrder(String code) {
        Order o = new Order(customer);
        o.setOrderCode(code);
        o.setTotalAmount(250_000.0);
        o.setStatus(Status.PENDING);
        o.setDeliveryAddress("1 Le Loi, Quan 1, Ho Chi Minh");
        o.setDeliveryLat(10.7769);
        o.setDeliveryLng(106.7009);
        return orderRepository.save(o);
    }

    @Test
    @DisplayName("Xác nhận đơn: ghi mốc xác nhận, chuyển ngay sang Đang giao và hẹn giờ")
    void confirmMovesStraightToShippingWithEta() {
        Order order = pendingOrder("DH-CONFIRM-1");

        Order confirmed = deliveryService.confirm(order.getId(), "Quan tri vien");

        assertEquals(Status.SHIPPING, confirmed.getStatus(),
                "sau khi xac nhan phai o Dang giao, khong dung o Da xac nhan");
        assertNotNull(confirmed.getConfirmedAt(), "phai luu moc gio xac nhan");
        assertNotNull(confirmed.getShippingStartedAt(), "phai luu moc bat dau giao");
        assertNotNull(confirmed.getEstimatedDeliveryAt(), "phai hen gio giao xong");
        assertNotNull(confirmed.getEstimatedDeliveryMinutes());
        assertTrue(confirmed.getEstimatedDeliveryMinutes() >= 5,
                "thoi gian du kien khong duoc duoi delivery.min-minutes");
        assertTrue(confirmed.getEstimatedDeliveryAt().isAfter(confirmed.getShippingStartedAt()),
                "gio hen phai sau gio bat dau giao");
    }

    @Test
    @DisplayName("Xác nhận ghi đủ hai mốc lịch sử: Đã xác nhận rồi Đang giao")
    void confirmWritesBothHistorySteps() {
        Order order = pendingOrder("DH-CONFIRM-2");

        deliveryService.confirm(order.getId(), "Quan tri vien");

        List<OrderStatusHistory> rows = historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId());
        assertEquals(2, rows.size(), "phai co dung 2 dong: CONFIRMED va SHIPPING");
        assertEquals(Status.CONFIRMED, rows.get(0).getStatus());
        assertEquals(Status.PENDING, rows.get(0).getOldStatus(), "dong dau ghi ro di tu PENDING");
        assertEquals(Status.SHIPPING, rows.get(1).getStatus());
        assertEquals(Status.CONFIRMED, rows.get(1).getOldStatus(), "dong hai ghi ro di tu CONFIRMED");
    }

    @Test
    @DisplayName("Xác nhận lần hai bị từ chối 409, không đổi mốc giờ đã lưu")
    void confirmTwiceIsRejectedAndKeepsOriginalTimes() {
        Order order = pendingOrder("DH-CONFIRM-3");
        Order first = deliveryService.confirm(order.getId(), "Quan tri vien");
        LocalDateTime firstStart = first.getShippingStartedAt();
        LocalDateTime firstEta = first.getEstimatedDeliveryAt();

        assertThrows(ConflictException.class,
                () -> deliveryService.confirm(order.getId(), "Quan tri vien"));

        Order reloaded = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(firstStart, reloaded.getShippingStartedAt(),
                "moc bat dau giao cua lan xac nhan dau phai duoc giu nguyen");
        assertEquals(firstEta, reloaded.getEstimatedDeliveryAt(),
                "gio hen cua lan xac nhan dau phai duoc giu nguyen");
        assertEquals(2, historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()).size(),
                "lan xac nhan bi tu choi khong duoc ghi lich su");
    }

    @Test
    @DisplayName("Xác nhận đơn đã hủy cũng bị từ chối")
    void confirmCancelledOrderIsRejected() {
        Order order = pendingOrder("DH-CONFIRM-4");
        order.setStatus(Status.CANCELLED);
        orderRepository.save(order);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> deliveryService.confirm(order.getId(), "Quan tri vien"));
        assertTrue(ex.getMessage().contains("Đã hủy"),
                "cau loi phai noi ro don dang o trang thai nao: " + ex.getMessage());
    }

    @Test
    @DisplayName("Đơn không tồn tại trả 404, không phải lỗi 500")
    void confirmMissingOrderIsNotFound() {
        assertThrows(NotFoundException.class,
                () -> deliveryService.confirm(999_999L, "Quan tri vien"));
    }

    @Test
    @DisplayName("Khoảng cách tính từ toạ độ thật, không phải số bịa")
    void distanceComesFromRealCoordinates() {
        Order order = pendingOrder("DH-CONFIRM-5");

        Order confirmed = deliveryService.confirm(order.getId(), "Quan tri vien");

        assertNotNull(confirmed.getDistanceKm(), "co toa do hai dau thi phai co khoang cach");
        assertTrue(confirmed.getDistanceKm() > 0 && confirmed.getDistanceKm() < 100,
                "khoang cach Go Vap - Quan 1 phai trong khoang hop ly, nhan duoc: "
                        + confirmed.getDistanceKm());
        assertEquals("STRAIGHT", confirmed.getEstimateSource(),
                "dinh tuyen tat trong test nen nguon phai la duong chim bay");
    }

    @Test
    @DisplayName("Thiếu toạ độ cả hai đầu: không bịa km, dùng thời gian mặc định")
    void missingCoordinatesGiveFallbackWithoutInventedDistance() {
        Order o = new Order(customer);
        o.setOrderCode("DH-CONFIRM-6");
        o.setTotalAmount(100_000.0);
        o.setStatus(Status.PENDING);
        // Khong co toa do, khong co dia chi: geocode tat nen khong tim duoc gi.
        Order order = orderRepository.save(o);

        DeliveryEstimateService.Estimate estimate = estimateService.estimate(order);

        assertEquals(DeliveryEstimateService.Source.FALLBACK, estimate.source());
        assertNotNull(estimate.sourceLabel(), "phai co nhan tieng Viet cho nguoi doc");
        assertNull(estimate.distanceKm(), "khong co toa do thi khong duoc tra ve mot so km");
        assertEquals(30, estimate.minutes(), "phai dung delivery.fallback-minutes");
    }

    @Test
    @DisplayName("Tiến trình nền chuyển đơn tới hạn sang Đã giao và ghi lịch sử")
    void schedulerCompletesDueOrder() {
        Order order = pendingOrder("DH-DUE-1");
        Order confirmed = deliveryService.confirm(order.getId(), "Quan tri vien");
        // Day gio hen ve qua khu: don da qua han giao.
        confirmed.setEstimatedDeliveryAt(LocalDateTime.now().minusMinutes(1));
        orderRepository.save(confirmed);

        int completed = deliveryService.completeDue();

        assertEquals(1, completed);
        Order reloaded = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(Status.DELIVERED, reloaded.getStatus());
        assertNotNull(reloaded.getDeliveredAt(), "phai luu moc giao xong");
        assertTrue(historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()).stream()
                        .anyMatch(h -> h.getStatus() == Status.DELIVERED),
                "phai co dong lich su DELIVERED");
    }

    @Test
    @DisplayName("Chạy tiến trình nền hai lần không tạo dòng lịch sử trùng")
    void schedulerIsIdempotent() {
        Order order = pendingOrder("DH-DUE-2");
        Order confirmed = deliveryService.confirm(order.getId(), "Quan tri vien");
        confirmed.setEstimatedDeliveryAt(LocalDateTime.now().minusMinutes(1));
        orderRepository.save(confirmed);

        assertEquals(1, deliveryService.completeDue());
        assertEquals(0, deliveryService.completeDue(), "lan thu hai khong con don nao toi han");

        long deliveredRows = historyRepository.findByOrderIdOrderByCreatedAtAsc(order.getId()).stream()
                .filter(h -> h.getStatus() == Status.DELIVERED)
                .count();
        assertEquals(1, deliveredRows, "chi duoc co dung mot dong DELIVERED");
    }

    @Test
    @DisplayName("Đơn chưa tới hạn thì tiến trình nền không đụng vào")
    void schedulerLeavesFutureOrdersAlone() {
        Order order = pendingOrder("DH-DUE-3");
        deliveryService.confirm(order.getId(), "Quan tri vien");

        assertEquals(0, deliveryService.completeDue());
        assertEquals(Status.SHIPPING, orderRepository.findById(order.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Tiến trình nền bỏ qua đơn không có mốc giờ (không tự bịa giờ)")
    void schedulerIgnoresOrderWithoutEta() {
        Order o = pendingOrder("DH-DUE-4");
        o.setStatus(Status.SHIPPING);
        o.setShippingStartedAt(LocalDateTime.now().minusHours(2));
        o.setEstimatedDeliveryAt(null);
        orderRepository.save(o);

        assertEquals(0, deliveryService.completeDue(),
                "khong co moc gio thi khong co gi de toi han");
        assertEquals(Status.SHIPPING, orderRepository.findById(o.getId()).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("Đơn cũ đang giao thiếu mốc giờ được vá để còn tự hoàn tất được")
    void backfillGivesLegacyShippingOrderAnEta() {
        Order o = pendingOrder("DH-LEGACY-1");
        o.setStatus(Status.SHIPPING);
        o.setShippingStartedAt(LocalDateTime.now().minusHours(3));
        o.setEstimatedDeliveryAt(null);
        orderRepository.save(o);

        int patched = deliveryService.backfillShippingEta();

        assertEquals(1, patched);
        Order reloaded = orderRepository.findById(o.getId()).orElseThrow();
        assertNotNull(reloaded.getEstimatedDeliveryAt(),
                "sau khi va phai co moc gio, neu khong don nam im mai mai");
        assertEquals(Status.SHIPPING, reloaded.getStatus(),
                "va moc gio khong duoc tu chuyen trang thai");
    }

    @Test
    @DisplayName("Vá mốc giờ chạy lại không đổi gì")
    void backfillIsIdempotent() {
        Order o = pendingOrder("DH-LEGACY-2");
        o.setStatus(Status.SHIPPING);
        o.setShippingStartedAt(LocalDateTime.now().minusHours(3));
        orderRepository.save(o);

        assertEquals(1, deliveryService.backfillShippingEta());
        LocalDateTime eta = orderRepository.findById(o.getId()).orElseThrow().getEstimatedDeliveryAt();
        assertEquals(0, deliveryService.backfillShippingEta(), "lan hai khong con don nao thieu moc gio");
        assertEquals(eta, orderRepository.findById(o.getId()).orElseThrow().getEstimatedDeliveryAt(),
                "moc gio da va phai giu nguyen");
    }

    @Test
    @DisplayName("Tiến trình nền không đụng vào đơn đã hủy dù có mốc giờ trong quá khứ")
    void schedulerNeverTouchesCancelledOrder() {
        Order o = pendingOrder("DH-DUE-5");
        o.setStatus(Status.CANCELLED);
        o.setEstimatedDeliveryAt(LocalDateTime.now().minusHours(1));
        orderRepository.save(o);

        deliveryService.completeDue();

        assertEquals(Status.CANCELLED,
                orderRepository.findById(o.getId()).orElseThrow().getStatus(),
                "don da huy la trang thai cuoi, khong duoc doi thanh Da giao");
    }

    @Test
    @DisplayName("ETA = thời gian chuẩn bị + quãng đường / tốc độ, không dưới mức tối thiểu")
    void etaFollowsConfiguredPrepAndSpeed() {
        // 27 km/h, chuan bi 5 phut: 9 km => 5 + 20 = 25 phut.
        assertEquals(25, estimateService.minutesFor(9.0));
        // 0,1 km o 27 km/h = 0,2 phut => lam tron len 1 phut, +5 chuan bi = 6.
        assertEquals(6, estimateService.minutesFor(0.1));
        // Lam tron len: 1 km o 27 km/h = 2,2 phut => 3 phut di duong.
        assertEquals(8, estimateService.minutesFor(1.0));
    }

    @Test
    @DisplayName("Đơn chưa vào luồng giao thì không có thông tin giao hàng")
    void pendingOrderHasNoShipmentInfo() {
        Order o = pendingOrder("DH-NOINFO-1");
        TrackingService tracking = new TrackingService(shipperLocationRepository, noGeocode, noRoute,
                "10.8271", "106.6886", "Kho test", false, 0);

        assertNull(tracking.build(o, List.of()).shipment(),
                "don Cho xac nhan chua co gi de hien thi ve giao hang");
    }

    @Test
    @DisplayName("Đơn đang giao có thông tin giao hàng đầy đủ cho giao diện khách")
    void shippingOrderExposesShipmentInfo() {
        Order order = pendingOrder("DH-INFO-1");
        Order confirmed = deliveryService.confirm(order.getId(), "Quan tri vien");
        TrackingService tracking = new TrackingService(shipperLocationRepository, noGeocode, noRoute,
                "10.8271", "106.6886", "Kho test", false, 0);

        TrackingService.Shipment shipment = tracking.build(confirmed, List.of()).shipment();

        assertNotNull(shipment);
        assertEquals("12 Nguyen Van Bao, Go Vap", shipment.warehouseAddress());
        assertNotNull(shipment.distanceKm());
        assertNotNull(shipment.estimatedAt());
        assertTrue(shipment.remainingSeconds() > 0, "don vua bat dau giao thi con thoi gian");
        assertNotNull(shipment.progress());
        assertTrue(shipment.progress() >= 0 && shipment.progress() <= 1);
        assertFalse(shipment.etaLabel().isBlank(), "phai co cau mo ta cho khach doc");
    }
}
