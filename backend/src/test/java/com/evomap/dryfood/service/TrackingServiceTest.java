package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.Status;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.ShipperLocation;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra du lieu trang theo doi don hang (chuc nang 3).
 *
 * <p>Trong tam khong phai "ve duoc ban do" ma la <b>khong bia du lieu</b>: thieu
 * cau hinh kho, thieu toa do, thieu vi tri shipper thi phai tra ve dung trang thai
 * thieu kem ly do, chu khong lap mot diem gia cho dep.
 *
 * <p>Moi goi mang ra ngoai deu bi tat trong test: bai test khong duoc phu thuoc
 * Internet, neu khong no se do khi mang truong hong hoac khi Nominatim chan IP.
 */
@DataJpaTest
@ActiveProfiles("test")
class TrackingServiceTest {

    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private OrderStatusHistoryRepository historyRepository;
    @Autowired
    private ShipperLocationRepository shipperLocationRepository;

    /** Geocode va dinh tuyen deu tat: tra ve rong / duong thang, khong goi mang. */
    private final GeocodingService noGeocode = new GeocodingService(false, "", "", 1);
    private final RouteService noRoute = new RouteService(false, "", 1, 0);

    private Customer customer;

    @BeforeEach
    void setUp() {
        customer = customerRepository.save(new Customer("Chu Don", "track@example.com", "0901234567",
                "12 Pham Ngu Lao, Quan 1, Ho Chi Minh"));
    }

    private TrackingService service(String lat, String lng) {
        return new TrackingService(shipperLocationRepository, noGeocode, noRoute,
                lat, lng, "Cua hang test", false, 0);
    }

    private Order order(Status status) {
        Order o = new Order(customer);
        o.setTotalAmount(200_000.0);
        o.setStatus(status);
        return orderRepository.save(o);
    }

    private List<OrderStatusHistory> history(Order o, Status... statuses) {
        List<OrderStatusHistory> rows = new ArrayList<>();
        LocalDateTime base = LocalDateTime.now().minusHours(statuses.length);
        for (int i = 0; i < statuses.length; i++) {
            rows.add(historyRepository.save(new OrderStatusHistory(o, statuses[i], "buoc " + i,
                    OrderStatusHistory.Actor.STAFF, "Nhan vien")));
        }
        return rows;
    }

    // ===================== Không bịa dữ liệu =====================

    @Test
    @DisplayName("Chưa cấu hình toạ độ kho: không có marker kho, và nói rõ vì sao")
    void withoutShopConfigThereIsNoShopMarker() {
        Order o = order(Status.PENDING);
        TrackingService.TrackingView view = service("", "").build(o, history(o, Status.PENDING));

        assertNull(view.shop(), "chua cau hinh thi khong duoc tu nghi ra mot toa do kho");
        assertFalse(view.hasMap(), "khong co diem nao thi khong co ban do");
        assertTrue(view.notices().stream().anyMatch(n -> n.contains("toạ độ kho")),
                "phai noi ro thieu cau hinh, thuc te: " + view.notices());
    }

    @Test
    @DisplayName("Toạ độ kho sai định dạng hoặc ngoài phạm vi bị coi là chưa cấu hình, không làm sập ứng dụng")
    void badShopCoordinateIsTreatedAsMissing() {
        Order o = order(Status.PENDING);
        // Chu, va gia tri ngoai -90..90: ca hai deu phai bi tu choi mem.
        assertNull(service("abc", "105.8").build(o, history(o, Status.PENDING)).shop());
        assertNull(service("21.02", "999").build(o, history(o, Status.PENDING)).shop());
        assertNotNull(service("21.0278", "105.8342").build(o, history(o, Status.PENDING)).shop());
    }

    @Test
    @DisplayName("Đơn đang giao mà shipper chưa gửi vị trí: nói rõ, không đặt shipper ở đâu đó")
    void shippingWithoutShipperLocationIsReported() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);

        TrackingService.TrackingView view = service("21.0278", "105.8342")
                .build(o, history(o, Status.PENDING, Status.CONFIRMED, Status.SHIPPING));

        assertNull(view.shipper());
        assertTrue(view.notices().stream().anyMatch(n -> n.contains("chưa gửi vị trí")),
                "thuc te: " + view.notices());
    }

    // ===================== Dòng thời gian =====================

    @Test
    @DisplayName("Đơn mới: bước chờ xác nhận là bước hiện tại, các bước sau chưa tới")
    void freshOrderTimelineMarksCurrentStep() {
        Order o = order(Status.PENDING);
        List<TrackingService.TimelineStep> steps = service("", "").build(o, history(o, Status.PENDING)).timeline();

        assertEquals(4, steps.size(), "luong thuong co 4 buoc");
        assertEquals("PENDING", steps.get(0).status());
        assertTrue(steps.get(0).current());
        assertFalse(steps.get(0).done());
        assertFalse(steps.get(1).current());
        assertNull(steps.get(1).at(), "chua toi thi khong co thoi gian");
    }

    @Test
    @DisplayName("Đơn đã giao: các bước trước là đã xong, bước cuối là hiện tại")
    void deliveredOrderTimelineIsAllDone() {
        Order o = order(Status.DELIVERED);
        List<TrackingService.TimelineStep> steps = service("", "").build(o,
                history(o, Status.PENDING, Status.CONFIRMED, Status.SHIPPING, Status.DELIVERED)).timeline();

        assertTrue(steps.get(0).done());
        assertTrue(steps.get(1).done());
        assertTrue(steps.get(2).done());
        assertTrue(steps.get(3).current());
        assertNotNull(steps.get(3).at());
    }

    @Test
    @DisplayName("Đơn bị hủy: thêm bước hủy ở cuối, không có bước nào bị coi là đang tới")
    void cancelledOrderTimelineAppendsCancelStep() {
        Order o = order(Status.CANCELLED);
        o.setCancelReason("Đổi ý, không muốn mua nữa");
        o.setCancelledAt(LocalDateTime.now());
        o.setCancelledBy("Chu Don");
        orderRepository.save(o);

        List<TrackingService.TimelineStep> steps = service("", "").build(o,
                history(o, Status.PENDING, Status.CANCELLED)).timeline();

        TrackingService.TimelineStep last = steps.get(steps.size() - 1);
        assertEquals("CANCELLED", last.status());
        assertTrue(last.current());
        assertTrue(last.description().contains("Đổi ý"), "ly do huy phai hien trong dong thoi gian");
        // Khong buoc nao khac duoc danh dau "dang o day": don nay se khong bao gio
        // di tiep, hien mot buoc dang cho se lam khach cho doi vo ich.
        long currentCount = steps.stream().filter(TrackingService.TimelineStep::current).count();
        assertEquals(1, currentCount);
    }

    @Test
    @DisplayName("Đơn cũ không có lịch sử: vẫn dựng được dòng thời gian từ trạng thái hiện có")
    void orderWithoutHistoryStillHasTimeline() {
        Order o = order(Status.CONFIRMED);
        List<TrackingService.TimelineStep> steps = service("", "").build(o, List.of()).timeline();
        assertEquals(4, steps.size());
        assertTrue(steps.get(1).current());
    }

    // ===================== Tuyến đường =====================

    @Test
    @DisplayName("Đơn chưa giao: không vẽ tuyến, tránh nói dối là hàng đã lên đường")
    void noRouteBeforeShipping() {
        Order o = order(Status.CONFIRMED);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);

        TrackingService.TrackingView view = service("21.0278", "105.8342").build(o, history(o, Status.PENDING));
        assertNull(view.route(), "chua giao thi khong co tuyen duong");
    }

    @Test
    @DisplayName("Đơn đang giao: có tuyến, và khi không gọi được OSRM thì ghi rõ là ước tính")
    void shippingOrderHasRouteWithHonestFallback() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);

        TrackingService.TrackingView view = service("21.0278", "105.8342")
                .build(o, history(o, Status.SHIPPING));

        assertNotNull(view.route());
        assertEquals("STRAIGHT", view.route().source(), "khong goi duoc OSRM thi dung duong thang");
        assertTrue(view.route().distanceMeters() > 1_000_000,
                "Ha Noi - TP.HCM phai ra hang tram km, thuc te: " + view.route().distanceMeters());
        assertTrue(view.notices().stream().anyMatch(n -> n.contains("ước tính")),
                "duong thang phai duoc ghi ro la uoc tinh: " + view.notices());
    }

    // ===================== Ghi toạ độ =====================

    @Test
    @DisplayName("Toạ độ giao hàng ngoài phạm vi bị từ chối thay vì vẽ giữa đại dương")
    void invalidDeliveryPointIsRejected() {
        Order o = order(Status.PENDING);
        TrackingService svc = service("", "");

        assertThrows(BadRequestException.class, () -> svc.setDeliveryPoint(o, 999.0, 106.0, null));
        assertThrows(BadRequestException.class, () -> svc.setDeliveryPoint(o, 10.0, -500.0, null));
        assertFalse(o.hasDeliveryPoint());
    }

    @Test
    @DisplayName("Khách bỏ ghim toạ độ: xoá điểm, không giữ lại toạ độ cũ")
    void clearingDeliveryPointRemovesIt() {
        Order o = order(Status.PENDING);
        TrackingService svc = service("", "");
        svc.setDeliveryPoint(o, 10.5, 106.5, "Dia chi");
        assertTrue(o.hasDeliveryPoint());

        svc.setDeliveryPoint(o, null, null, null);
        assertFalse(o.hasDeliveryPoint());
    }

    @Test
    @DisplayName("Chỉ đơn đang giao mới nhận cập nhật vị trí shipper")
    void shipperLocationOnlyWhileShipping() {
        Order pending = order(Status.CONFIRMED);
        TrackingService svc = service("", "");

        assertThrows(BadRequestException.class,
                () -> svc.updateShipperLocation(pending, 10.5, 106.5, "Anh Ba", "0909"));
        assertTrue(shipperLocationRepository.findByOrderId(pending.getId()).isEmpty());
    }

    @Test
    @DisplayName("Cập nhật vị trí shipper: lưu lại và trả về trong dữ liệu theo dõi")
    void shipperLocationIsSavedAndExposed() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);

        TrackingService svc = service("21.0278", "105.8342");
        ShipperLocation saved = svc.updateShipperLocation(o, 10.5, 106.5, "Anh Ba", "0909123456");
        assertEquals("Anh Ba", saved.getShipperName());
        assertNotNull(saved.getUpdatedAt());

        TrackingService.TrackingView view = svc.build(o, history(o, Status.SHIPPING));
        assertNotNull(view.shipper());
        assertEquals("SHIPPER", view.shipper().kind());
        assertEquals(10.5, view.shipper().lat());
        assertNotNull(view.shipperLocationAge(), "phai co moc 'cap nhat luc nao' de biet vi tri cu hay moi");
        // Co vi tri shipper thi tuyen tinh tu shipper, khong phai tu kho: cau hoi cua
        // khach la "shipper con cach bao xa".
        assertEquals(10.5, view.route().points().get(0)[0], 1e-9);
    }

    @Test
    @DisplayName("Gửi vị trí dồn dập bị chặn để không đốt băng thông và ghi đè liên tục")
    void shipperLocationHasMinimumInterval() {
        Order o = order(Status.SHIPPING);
        TrackingService svc = new TrackingService(shipperLocationRepository, noGeocode, noRoute,
                "", "", "CH", false, 60);

        svc.updateShipperLocation(o, 10.5, 106.5, "Anh Ba", null);
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> svc.updateShipperLocation(o, 10.6, 106.6, "Anh Ba", null));
        assertTrue(ex.getMessage().contains("chờ"), "thuc te: " + ex.getMessage());
    }

    // ===================== Không hiện dữ liệu chết =====================

    @Test
    @DisplayName("Đơn đã hủy: không vẽ tuyến và không hiện vị trí shipper cũ")
    void cancelledOrderHidesMapData() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);
        TrackingService svc = service("21.0278", "105.8342");
        svc.updateShipperLocation(o, 10.5, 106.5, "Anh Ba", null);

        // Huy don sau khi da co vi tri shipper: du lieu cu con trong DB nhung
        // khong duoc hien ra nua.
        o.setStatus(Status.CANCELLED);
        orderRepository.save(o);

        TrackingService.TrackingView view = svc.build(o, history(o, Status.SHIPPING, Status.CANCELLED));
        assertNull(view.shipper(), "don huy khong duoc hien thi shipper dang chay");
        assertNull(view.route(), "don huy khong duoc ve tuyen duong");
        assertTrue(view.notices().stream().anyMatch(n -> n.contains("đã hủy")),
                "phai noi ro don da huy: " + view.notices());
    }

    @Test
    @DisplayName("Đơn đã giao xong: ẩn marker shipper dù vị trí cuối còn lưu")
    void deliveredOrderHidesShipper() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);
        TrackingService svc = service("21.0278", "105.8342");
        svc.updateShipperLocation(o, 10.5, 106.5, "Anh Ba", null);

        o.setStatus(Status.DELIVERED);
        orderRepository.save(o);

        TrackingService.TrackingView view = svc.build(o, history(o, Status.SHIPPING, Status.DELIVERED));
        assertNull(view.shipper(), "giao xong thi khong con ai dang tren duong");
        assertNotNull(view.route(), "nhung van giu tuyen de khach xem lai hanh trinh");
    }

    // ===================== Mô phỏng =====================

    @Test
    @DisplayName("Mô phỏng mặc định tắt: gọi vào bị từ chối, không âm thầm tạo dữ liệu giả")
    void simulationIsOffByDefault() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.77);
        o.setDeliveryLng(106.70);
        orderRepository.save(o);

        TrackingService svc = service("21.0278", "105.8342");
        assertFalse(svc.isSimulationEnabled());
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> svc.simulateShipperLocation(o, 0.5));
        assertTrue(ex.getMessage().contains("mô phỏng"), "thuc te: " + ex.getMessage());
        assertTrue(shipperLocationRepository.findByOrderId(o.getId()).isEmpty());
    }

    @Test
    @DisplayName("Mô phỏng khi bật: đặt shipper đúng trên tuyến, và dữ liệu tự khai là mô phỏng")
    void simulationPlacesShipperOnRouteAndFlagsIt() {
        Order o = order(Status.SHIPPING);
        o.setDeliveryLat(10.0);
        o.setDeliveryLng(106.0);
        orderRepository.save(o);

        TrackingService svc = new TrackingService(shipperLocationRepository, noGeocode, noRoute,
                "20.0", "105.0", "Kho", true, 0);

        svc.simulateShipperLocation(o, 0.5);
        TrackingService.TrackingView view = svc.build(o, history(o, Status.SHIPPING));

        assertEquals(15.0, view.shipper().lat(), 1e-9, "nua duong giua 20 va 10");
        assertEquals(105.5, view.shipper().lng(), 1e-9, "nua duong giua 105 va 106");
        assertTrue(view.simulation(), "giao dien dua vao co nay de hien nhan 'vi tri mo phong'");
    }

    @Test
    @DisplayName("Mô phỏng không chạy khi thiếu toạ độ kho hoặc điểm giao")
    void simulationNeedsBothEnds() {
        Order o = order(Status.SHIPPING);
        TrackingService svc = new TrackingService(shipperLocationRepository, noGeocode, noRoute,
                "", "", "Kho", true, 0);

        assertThrows(BadRequestException.class, () -> svc.simulateShipperLocation(o, 0.5));
    }

    @Test
    @DisplayName("Geocode tắt hoặc thiếu User-Agent thì không gọi mạng, trả rỗng")
    void geocodingIsOffWithoutConfiguration() {
        assertFalse(new GeocodingService(false, "Dryfood/1.0", "", 1).isAvailable());
        // Nominatim yeu cau User-Agent nhan dien ung dung; thieu thi bi chan, nen
        // coi nhu tat thay vi gui mot yeu cau chac chan bi tu choi.
        assertFalse(new GeocodingService(true, "", "", 1).isAvailable());
        assertTrue(new GeocodingService(true, "Dryfood/1.0", "", 1).isAvailable());
        assertTrue(new GeocodingService(false, "", "", 1).geocode("Hanoi").isEmpty());
    }

    @Test
    @DisplayName("Khoảng cách haversine đúng cỡ: Hà Nội – TP.HCM khoảng 1.100–1.200 km")
    void haversineIsSane() {
        double meters = RouteService.haversineMeters(21.0278, 105.8342, 10.7769, 106.7009);
        assertTrue(meters > 1_100_000 && meters < 1_200_000, "thuc te: " + meters);
    }

    @Test
    @DisplayName("Đường dự phòng luôn nói rõ nó là đường dự phòng")
    void straightRouteIsLabelled() {
        RouteService.Route r = RouteService.straight(21.0, 105.8, 21.1, 105.9);
        assertEquals("STRAIGHT", r.source());
        assertFalse(r.isRealRoad());
        assertEquals(2, r.points().size());
        assertTrue(r.distanceMeters() > 0);
        assertTrue(r.durationSeconds() > 0);
    }

    @Test
    @DisplayName("Tuổi của vị trí đọc được bằng tiếng Việt")
    void humanAgeReadsNaturally() {
        assertEquals("vừa xong", TrackingService.humanAge(LocalDateTime.now()));
        assertTrue(TrackingService.humanAge(LocalDateTime.now().minusMinutes(5)).contains("phút"));
        assertTrue(TrackingService.humanAge(LocalDateTime.now().minusHours(3)).contains("giờ"));
        assertNull(TrackingService.humanAge(null));
    }
}
