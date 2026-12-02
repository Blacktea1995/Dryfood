package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.ShipperLocation;
import com.evomap.dryfood.repository.ShipperLocationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dung du lieu cho trang theo doi don hang: dong thoi gian + cac diem tren ban do.
 *
 * <p>Nguyen tac quan trong nhat cua lop nay: <b>khong bia du lieu</b>. Neu chua co
 * toa do kho, chua geocode duoc dia chi, hoac shipper chua gui vi tri, thi tra ve
 * dung trang thai do (null / rong) kem ly do de giao dien an phan tuong ung. Mot
 * ban do ve mot diem giao bia ra con te hon mot trang chi co dong thoi gian, vi
 * khach se tin vao toa do sai.
 */
@Service
public class TrackingService {

    /** Toa do cua hang/kho, lay tu cau hinh. Null = chua cau hinh. */
    private final Double shopLat;
    private final Double shopLng;
    private final String shopName;

    private final ShipperLocationRepository shipperLocationRepository;
    private final GeocodingService geocodingService;
    private final RouteService routeService;

    /** Che do mo phong, mac dinh tat. Bat thi giao dien phai ghi ro "vi tri mo phong". */
    private final boolean simulationEnabled;

    /** Toi thieu bao nhieu giay giua hai lan cap nhat vi tri shipper. */
    private final int minIntervalSeconds;

    /**
     * Nguon toa do kho du phong, dung khi {@code shop.location.*} de trong.
     *
     * <p>Toa do nay khong phai doan: no la ket qua geocode dia chi kho cau hinh o
     * {@code delivery.warehouse.address}, hoac toa do kho trong
     * {@code delivery.warehouse.lat/lng} — cung mot nguon voi con so khoang cach,
     * nen marker va khoang cach khong the noi hai chuyen khac nhau.
     *
     * <p>Null trong test va khi khong co bean: giu nguyen hanh vi cu la "chua cau
     * hinh thi khong ve kho".
     */
    private final DeliveryEstimateService deliveryEstimateService;

    private static final Logger log = LoggerFactory.getLogger(TrackingService.class);

    /**
     * Chong goi lai lien tuc viec tu chua toa do cho mot don.
     *
     * <p>Trang theo doi tu lam moi moi 10 giay. Khong co bo dem nay thi mot don
     * khong geocode duoc se goi Nominatim (tran 1 yeu cau/giay) moi 10 giay, mai
     * mai, cho toi khi dich vu chan luon ca nhung don khac.
     */
    private final Map<Long, Instant> selfHealRetryAfter = new ConcurrentHashMap<>();

    /** Bao lau thi thu tu chua lai mot don da that bai. */
    private static final Duration SELF_HEAL_RETRY = Duration.ofMinutes(30);

    public TrackingService(
            ShipperLocationRepository shipperLocationRepository,
            GeocodingService geocodingService,
            RouteService routeService,
            @Value("${shop.location.lat:}") String shopLat,
            @Value("${shop.location.lng:}") String shopLng,
            @Value("${shop.location.name:Cửa hàng Dryfood}") String shopName,
            @Value("${tracking.simulation.enabled:false}") boolean simulationEnabled,
            @Value("${tracking.location.min-interval-seconds:5}") int minIntervalSeconds) {
        this(shipperLocationRepository, geocodingService, routeService, shopLat, shopLng,
                shopName, simulationEnabled, minIntervalSeconds, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public TrackingService(
            ShipperLocationRepository shipperLocationRepository,
            GeocodingService geocodingService,
            RouteService routeService,
            @Value("${shop.location.lat:}") String shopLat,
            @Value("${shop.location.lng:}") String shopLng,
            @Value("${shop.location.name:Cửa hàng Dryfood}") String shopName,
            @Value("${tracking.simulation.enabled:false}") boolean simulationEnabled,
            @Value("${tracking.location.min-interval-seconds:5}") int minIntervalSeconds,
            DeliveryEstimateService deliveryEstimateService) {
        this.shipperLocationRepository = shipperLocationRepository;
        this.geocodingService = geocodingService;
        this.routeService = routeService;
        this.shopLat = parseCoordinate(shopLat, -90, 90);
        this.shopLng = parseCoordinate(shopLng, -180, 180);
        this.shopName = shopName;
        this.simulationEnabled = simulationEnabled;
        this.minIntervalSeconds = Math.max(0, minIntervalSeconds);
        this.deliveryEstimateService = deliveryEstimateService;
    }

    /**
     * Doc mot toa do tu cau hinh.
     *
     * <p>Cau hinh sai (chu, ngoai pham vi) thi coi nhu CHUA cau hinh va ghi log,
     * khong nem loi luc khoi dong: mot gia tri go sai trong application.properties
     * khong duoc lam ca ung dung khong chay duoc.
     */
    private static Double parseCoordinate(String raw, double min, double max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            double v = Double.parseDouble(raw.trim());
            if (v < min || v > max) {
                return null;
            }
            return v;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Che do mo phong co dang bat khong — endpoint mo phong phai hoi truoc khi chay. */
    public boolean isSimulationEnabled() {
        return simulationEnabled;
    }

    /**
     * Toa do kho dang dung de ve ban do: uu tien {@code shop.location.*}, sau do
     * den toa do kho cua phan tinh khoang cach.
     *
     * <p>Tra ve null khi ca hai deu khong co — nghia la chua co can cu nao de ve,
     * va giao dien phai an marker thay vi ve mot diem tuong tuong.
     */
    private GeocodingService.Point shopPointOrNull() {
        if (shopLat != null && shopLng != null) {
            return new GeocodingService.Point(shopLat, shopLng);
        }
        return deliveryEstimateService == null ? null : deliveryEstimateService.warehousePointOrNull();
    }

    public boolean isShopLocated() {
        return shopPointOrNull() != null;
    }

    // ===================== Dong thoi gian =====================

    /**
     * Mot buoc trong dong thoi gian, da dich sang chu de hien thi.
     *
     * <p>Khong tra thang entity: entity co ten nguoi thuc hien va ghi chu noi bo,
     * con giao dien can nhan ngan gon va biet buoc nao da xong / dang lam / chua toi.
     */
    public record TimelineStep(
            String status,
            String label,
            String description,
            String actorType,
            String actorName,
            LocalDateTime at,
            /** true = da xong, "current" = dang o buoc nay, false = chua toi. */
            boolean done,
            boolean current) {
    }

    private static final List<Order.Status> FLOW = List.of(
            Order.Status.PENDING,
            Order.Status.CONFIRMED,
            Order.Status.SHIPPING,
            Order.Status.DELIVERED);

    private static String label(Order.Status status) {
        return switch (status) {
            case PENDING -> "Chờ xác nhận";
            case CONFIRMED -> "Đã xác nhận";
            case SHIPPING -> "Đang giao hàng";
            case DELIVERED -> "Đã giao hàng";
            case CANCELLED -> "Đã hủy";
        };
    }

    private static String description(Order.Status status) {
        return switch (status) {
            case PENDING -> "Đơn đã được tạo và đang chờ cửa hàng xác nhận.";
            case CONFIRMED -> "Cửa hàng đã xác nhận đơn và đang chuẩn bị hàng.";
            case SHIPPING -> "Đơn đã rời kho và đang trên đường tới bạn.";
            case DELIVERED -> "Đơn đã được giao thành công.";
            case CANCELLED -> "Đơn đã bị hủy.";
        };
    }

    /**
     * Dung dong thoi gian cho mot don.
     *
     * <p>Don bi huy khong di theo luong thuong: hien cac buoc da di qua roi them
     * buoc huy o cuoi, thay vi ve mot loat buoc "chua toi" cho mot don se khong
     * bao gio toi do.
     */
    public List<TimelineStep> timeline(Order order, List<OrderStatusHistory> history) {
        List<TimelineStep> steps = new ArrayList<>();
        boolean cancelled = order.getStatus() == Order.Status.CANCELLED;

        // Moc thoi gian that cua tung trang thai (neu co trong lich su).
        for (Order.Status status : FLOW) {
            OrderStatusHistory hit = lastOf(history, status);
            boolean reached = hit != null;
            boolean isCurrent = !cancelled && order.getStatus() == status;
            boolean done = reached && !isCurrent;

            if (!reached && !isCurrent) {
                // Chua toi buoc nay: van hien de khach biet con gi phia truoc, nhung
                // khong co thoi gian.
                steps.add(new TimelineStep(status.name(), label(status), description(status),
                        null, null, null, false, false));
                continue;
            }
            steps.add(new TimelineStep(
                    status.name(),
                    label(status),
                    description(status),
                    hit != null && hit.getActorType() != null ? hit.getActorType().name() : null,
                    hit != null ? hit.getActorName() : null,
                    hit != null ? hit.getCreatedAt() : null,
                    done,
                    isCurrent));
        }

        if (cancelled) {
            OrderStatusHistory hit = lastOf(history, Order.Status.CANCELLED);
            steps.add(new TimelineStep(
                    Order.Status.CANCELLED.name(),
                    label(Order.Status.CANCELLED),
                    order.getCancelReason() != null && !order.getCancelReason().isBlank()
                            ? "Lý do: " + order.getCancelReason()
                            : description(Order.Status.CANCELLED),
                    hit != null && hit.getActorType() != null ? hit.getActorType().name() : null,
                    hit != null ? hit.getActorName() : order.getCancelledBy(),
                    hit != null ? hit.getCreatedAt() : order.getCancelledAt(),
                    true,
                    true));
        }
        return steps;
    }

    private static OrderStatusHistory lastOf(List<OrderStatusHistory> history, Order.Status status) {
        OrderStatusHistory found = null;
        for (OrderStatusHistory h : history) {
            if (h.getStatus() == status) {
                found = h;
            }
        }
        return found;
    }

    // ===================== Ban do =====================

    /** Mot diem tren ban do. {@code kind} de giao dien chon bieu tuong. */
    public record MapPoint(String kind, String label, double lat, double lng, String note) {
    }

    /** Tuyen duong di, kem co cho biet day la duong that hay du phong. */
    public record RouteView(List<double[]> points, double distanceMeters, double durationSeconds,
                            String source) {
    }

    /**
     * Toan bo du lieu ban do cua mot don.
     *
     * @param shop           toa do kho, null neu chua cau hinh
     * @param delivery       toa do diem giao, null neu chua geocode duoc
     * @param shipper        vi tri shipper, null neu chua ai gui
     * @param route          tuyen tu kho (hoac tu shipper) toi diem giao
     * @param notices        ly do vi sao thieu du lieu, de giao dien noi thay vi im lang
     */
    /**
     * Thong tin giao hang mo phong cua don: khoang cach, thoi gian du kien, moc gio.
     *
     * <p>Tat ca deu doc tu DB (da tinh va luu luc nhan vien xac nhan don), khong
     * tinh lai theo dong ho trinh duyet. Nho vay hai may khac nhau mo cung mot don
     * se thay cung mot con so.
     *
     * @param warehouseAddress  dia chi kho da dung de tinh, null neu don cu chua co
     * @param distanceKm        km, null khi khong xac dinh duoc (khong bia so)
     * @param estimatedMinutes  so phut giao du kien
     * @param estimatedAt       moc gio du kien giao xong
     * @param remainingSeconds  so giay con lai tinh tu bay gio, 0 khi da qua gio
     * @param progress          0..1 tien do tren tuyen, de ve xe chay tren ban do
     * @param estimateSource    ROUTE / STRAIGHT / FALLBACK — de giao dien noi that
     * @param etaLabel          cau mo ta da dich, null khi don chua vao luong giao
     */
    public record Shipment(
            String warehouseAddress,
            String deliveryAddress,
            Double distanceKm,
            Integer estimatedMinutes,
            LocalDateTime estimatedAt,
            LocalDateTime confirmedAt,
            LocalDateTime shippingStartedAt,
            LocalDateTime deliveredAt,
            long remainingSeconds,
            /** 0..1 tien do tren tuyen; null khi chua xac dinh duoc moc gio. */
            Double progress,
            String estimateSource,
            String estimateSourceLabel,
            String etaLabel) {
    }

    public record TrackingView(
            Long orderId,
            String orderCode,
            String status,
            String statusLabel,
            List<TimelineStep> timeline,
            MapPoint shop,
            MapPoint delivery,
            MapPoint shipper,
            RouteView route,
            boolean simulation,
            String shipperLocationAge,
            List<String> notices,
            Shipment shipment) {

        public boolean hasMap() {
            return delivery != null || shop != null || shipper != null;
        }
    }

    /**
     * Nhan tieng Viet cho nguon cua con so khoang cach.
     *
     * <p>Giao dien phai noi ro con so la duong that hay uoc tinh: khach dua vao
     * "con 12 phut" de quyet dinh co o nha cho nhan hang khong.
     */
    private static String estimateSourceLabel(String source) {
        if (source == null) {
            return null;
        }
        return switch (source) {
            case "ROUTE" -> "Quãng đường thực tế";
            case "STRAIGHT" -> "Ước tính theo đường chim bay";
            case "FALLBACK" -> "Ước tính theo thời gian mặc định";
            default -> null;
        };
    }

    /** Dung phan giao hang cua don. Don chua vao luong giao thi tat ca deu null. */
    private Shipment shipment(Order order) {
        Order.Status st = order.getStatus();
        boolean inFlow = st == Order.Status.CONFIRMED || st == Order.Status.SHIPPING
                || st == Order.Status.DELIVERED;
        if (!inFlow) {
            return null;
        }

        long remaining = 0;
        if (order.getEstimatedDeliveryAt() != null && st == Order.Status.SHIPPING) {
            remaining = Math.max(0, Duration.between(LocalDateTime.now(),
                    order.getEstimatedDeliveryAt()).getSeconds());
        }

        String etaLabel;
        if (st == Order.Status.DELIVERED) {
            etaLabel = "Đơn đã được giao thành công.";
        } else if (order.getEstimatedDeliveryAt() == null) {
            etaLabel = "Chưa xác định được thời gian giao dự kiến.";
        } else if (remaining <= 0) {
            etaLabel = "Đơn đang được giao, dự kiến giao trong ít phút nữa.";
        } else {
            etaLabel = "Dự kiến giao sau " + humanDuration(remaining) + ".";
        }

        String address = order.getDeliveryAddress();
        if (address == null || address.isBlank()) {
            address = order.getCustomer() == null ? null : order.getCustomer().getAddress();
        }

        return new Shipment(
                order.getWarehouseAddress(),
                address,
                order.getDistanceKm(),
                order.getEstimatedDeliveryMinutes(),
                order.getEstimatedDeliveryAt(),
                order.getConfirmedAt(),
                order.getShippingStartedAt(),
                order.getDeliveredAt(),
                remaining,
                order.getDeliveryProgress(),
                order.getEstimateSource(),
                estimateSourceLabel(order.getEstimateSource()),
                etaLabel);
    }

    /** "12 phút", "1 giờ 5 phút" — doc duoc, khong phai so giay. */
    public static String humanDuration(long seconds) {
        long totalMinutes = Math.max(1, (seconds + 59) / 60);
        if (totalMinutes < 60) {
            return totalMinutes + " phút";
        }
        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;
        return minutes == 0 ? hours + " giờ" : hours + " giờ " + minutes + " phút";
    }

    /** Nhan tieng Viet ngan gon cho ly do thieu du lieu. */
    public static String humanAge(LocalDateTime at) {
        if (at == null) {
            return null;
        }
        Duration d = Duration.between(at, LocalDateTime.now());
        long minutes = d.toMinutes();
        if (minutes < 1) {
            return "vừa xong";
        }
        if (minutes < 60) {
            return minutes + " phút trước";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + " giờ trước";
        }
        return (hours / 24) + " ngày trước";
    }

    /**
     * Dung du lieu ban do cho mot don.
     *
     * <p>Tuyen duong tinh tu vi tri shipper neu co (khach can biet "shipper con cach
     * bao xa"), nguoc lai tu kho. Chi ve tuyen khi don dang giao hoac đa giao —
     * ve mot tuyen cho don con dang chuan bi la noi voi khach rang hang da len
     * duong trong khi chua.
     */
    public TrackingView build(Order order, List<OrderStatusHistory> history) {
        List<String> notices = new ArrayList<>();

        MapPoint shopPoint = null;
        GeocodingService.Point base = shopPointOrNull();
        if (base != null) {
            shopPoint = new MapPoint("SHOP", shopName, base.lat(), base.lng(), "Kho / cửa hàng");
        } else {
            notices.add("Chưa cấu hình toạ độ kho nên bản đồ chưa hiện điểm lấy hàng.");
        }

        MapPoint deliveryPoint = null;
        if (order.hasDeliveryPoint()) {
            deliveryPoint = new MapPoint("DELIVERY", "Điểm giao hàng",
                    order.getDeliveryLat(), order.getDeliveryLng(),
                    order.getDeliveryAddress());
        } else {
            notices.add("Chưa xác định được toạ độ địa chỉ giao hàng nên bản đồ chưa hiện điểm giao.");
        }

        boolean cancelled = order.getStatus() == Order.Status.CANCELLED;
        if (cancelled) {
            notices.add("Đơn đã hủy nên không hiển thị bản đồ giao hàng.");
        }

        // Vi tri shipper chi co nghia khi don dang giao. Don da giao xong hoac da
        // huy ma van ve mot chiec xe tren ban do se khien khach tuong hang con dang
        // tren duong.
        MapPoint shipperPoint = null;
        String age = null;
        Optional<ShipperLocation> loc = cancelled
                ? Optional.empty()
                : shipperLocationRepository.findByOrderId(order.getId());
        if (loc.isPresent() && order.getStatus() == Order.Status.SHIPPING) {
            ShipperLocation s = loc.get();
            shipperPoint = new MapPoint("SHIPPER",
                    s.getShipperName() == null || s.getShipperName().isBlank()
                            ? "Người giao hàng" : s.getShipperName(),
                    s.getLat(), s.getLng(),
                    s.getShipperPhone());
            age = humanAge(s.getUpdatedAt());
        } else if (order.getStatus() == Order.Status.SHIPPING) {
            notices.add("Người giao hàng chưa gửi vị trí nên bản đồ chưa có điểm đang giao.");
        }

        RouteView route = null;
        boolean deliverable = !cancelled && (order.getStatus() == Order.Status.SHIPPING
                || order.getStatus() == Order.Status.DELIVERED);
        if (deliverable && deliveryPoint != null) {
            // Uu tien ve tu shipper: cau hoi cua khach la "shipper con cach bao xa".
            MapPoint from = shipperPoint != null ? shipperPoint : shopPoint;
            if (from != null) {
                RouteService.Route r = routeService.route(
                        from.lat(), from.lng(), deliveryPoint.lat(), deliveryPoint.lng());
                route = new RouteView(r.points(), r.distanceMeters(), r.durationSeconds(), r.source());
                if (!r.isRealRoad()) {
                    notices.add("Không lấy được đường đi thực tế nên tuyến chỉ là đường nối trực tiếp, "
                            + "khoảng cách và thời gian là ước tính.");
                }
            }
        }

        Order.Status st = order.getStatus();
        return new TrackingView(
                order.getId(),
                order.getOrderCode(),
                st.name(),
                label(st),
                timeline(order, history),
                shopPoint,
                deliveryPoint,
                shipperPoint,
                route,
                simulationEnabled,
                age,
                notices,
                shipment(order));
    }

    // ===================== Ghi du lieu =====================

    /**
     * Luu toa do diem giao cho don.
     *
     * <p>Goi tu hai noi: luc tao don (geocode tu dia chi khach) va khi khach tu ghim
     * tren ban do. Toa do ngoai pham vi bi tu choi — mot diem sai lam ban do ve
     * giua dai duong, va khong ai nghĩ do la loi nhap.
     */
    @Transactional
    public void setDeliveryPoint(Order order, Double lat, Double lng, String address) {
        if (lat == null || lng == null) {
            // Xoa diem: khach bo ghim. Hop le.
            order.setDeliveryLat(null);
            order.setDeliveryLng(null);
            return;
        }
        if (!GeocodingService.validLat(lat) || !GeocodingService.validLng(lng)) {
            throw new BadRequestException("Toạ độ không hợp lệ.");
        }
        order.setDeliveryLat(lat);
        order.setDeliveryLng(lng);
        if (address != null && !address.isBlank()) {
            order.setDeliveryAddress(address.trim());
        }
    }

    /**
     * Tu va toa do va khoang cach cho don cu, chay moi lan khach mo trang theo doi.
     *
     * <p>Ly do phai co: don tao truoc khi bat geocode (hoac luc mang hong) nam lai
     * vinh vien o trang thai "chua xac dinh khoang cach" — dung nhu anh chup man
     * hinh, khoang cach trong va thoi gian la 30 phut mac dinh, du dia chi hai dau
     * hoan toan geocode duoc. Khong ai bam nut gi de sua, nen neu khong tu va thi
     * don do sai mai.
     *
     * <p>Ba rang buoc:
     * <ul>
     *   <li>Chi don da vao luong giao. Don con cho xac nhan thi chua co gi de noi.</li>
     *   <li>Chi ghi khi dang thieu. Don da co so thi khong tinh lai, de con so khach
     *       da thay khong tu nhay trong luc ho dang xem.</li>
     *   <li>Khong bao gio day {@code estimated_delivery_at} cua don dang giao: lich
     *       tu hoan tat dua vao dung moc do, doi no la don khong bao gio tu dong.
     *       Chi dien khi moc dang trong.</li>
     * </ul>
     *
     * <p>That bai thi nho 30 phut roi moi thu lai — neu khong, trang tu lam moi moi
     * 10 giay se goi Nominatim lien tuc cho mot dia chi da biet la khong tim duoc.
     *
     * @return true neu da thay doi don va nguoi goi can luu lai
     */
    public boolean refreshDeliveryEstimate(Order order) {
        if (order == null || deliveryEstimateService == null) {
            return false;
        }
        Order.Status st = order.getStatus();
        if (st != Order.Status.CONFIRMED && st != Order.Status.SHIPPING
                && st != Order.Status.DELIVERED) {
            return false;
        }

        // Da co ca diem giao lan mot con so khong phai mac dinh: khong co gi de va.
        boolean needsPoint = !order.hasDeliveryPoint();
        boolean needsNumbers = order.getDistanceKm() == null
                || order.getEstimateSource() == null
                || "FALLBACK".equals(order.getEstimateSource());
        if (!needsPoint && !needsNumbers) {
            return false;
        }

        Instant retryAfter = selfHealRetryAfter.get(order.getId());
        if (retryAfter != null && Instant.now().isBefore(retryAfter)) {
            return false;
        }

        boolean changed = false;
        try {
            if (needsPoint) {
                // Geocode o day, truoc khi tinh, de ca ban do va con so khoang cach
                // dung chung mot toa do va chi ton mot lan goi mang.
                String address = order.getDeliveryAddress();
                if (address == null || address.isBlank()) {
                    address = order.getCustomer() == null ? null : order.getCustomer().getAddress();
                }
                if (address != null && !address.isBlank()) {
                    Optional<GeocodingService.Point> found =
                            geocodingService.geocodeBestEffort(address);
                    if (found.isPresent()) {
                        order.setDeliveryLat(found.get().lat());
                        order.setDeliveryLng(found.get().lng());
                        changed = true;
                    }
                }
            }

            DeliveryEstimateService.Estimate estimate = deliveryEstimateService.estimate(order);
            if (estimate.source() == DeliveryEstimateService.Source.FALLBACK) {
                // Khong co toa do that. Khong bia so: giu nguyen trang thai thieu du
                // lieu, va cho 30 phut moi thu lai.
                selfHealRetryAfter.put(order.getId(), Instant.now().plus(SELF_HEAL_RETRY));
                if (changed) {
                    log.info("[Tracking] Don {} da co toa do giao nhung chua tinh duoc khoang cach",
                            order.getId());
                }
                return changed;
            }

            order.setDistanceKm(estimate.distanceKm());
            order.setEstimatedDeliveryMinutes(estimate.minutes());
            order.setEstimateSource(estimate.source().name());
            if (order.getWarehouseAddress() == null || order.getWarehouseAddress().isBlank()) {
                order.setWarehouseAddress(estimate.warehouseAddress());
            }
            // Chi dien moc gio khi dang trong. Da co thi de nguyen.
            if (order.getEstimatedDeliveryAt() == null && st == Order.Status.SHIPPING) {
                LocalDateTime start = order.getShippingStartedAt() != null
                        ? order.getShippingStartedAt()
                        : order.getConfirmedAt() != null ? order.getConfirmedAt() : LocalDateTime.now();
                order.setShippingStartedAt(order.getShippingStartedAt() == null ? start : order.getShippingStartedAt());
                order.setEstimatedDeliveryAt(
                        deliveryEstimateService.estimatedArrival(start, estimate.minutes()));
            }
            selfHealRetryAfter.remove(order.getId());
            log.info("[Tracking] Da tu va don {}: {} km, {} phut, nguon {}",
                    order.getId(), estimate.distanceKm(), estimate.minutes(), estimate.source());
            return true;
        } catch (Exception e) {
            // Mang hong khong duoc lam hong trang theo doi don.
            selfHealRetryAfter.put(order.getId(), Instant.now().plus(SELF_HEAL_RETRY));
            log.warn("[Tracking] Khong tu va duoc don {}: {}", order.getId(), e.toString());
            return changed;
        }
    }

    /**
     * Thu geocode dia chi giao hang. Khong bat buoc thanh cong: khong tim thay thi
     * don van tao binh thuong, chi khong co diem tren ban do.
     */
    public void tryGeocodeDelivery(Order order, String address) {
        if (address == null || address.isBlank()) {
            return;
        }
        order.setDeliveryAddress(address.trim());
        if (order.hasDeliveryPoint()) {
            return;
        }
        geocodingService.geocodeBestEffort(address).ifPresent(p -> {
            order.setDeliveryLat(p.lat());
            order.setDeliveryLng(p.lng());
        });
    }

    /**
     * Cap nhat vi tri nguoi giao hang cho mot don.
     *
     * <p>Chi nhan khi don dang giao: vi tri cua don da giao xong hoac da huy la du
     * lieu chet, va nhan vao chi lam ban do hien mot chiec xe dang chay vong quanh
     * mot don da xong.
     */
    @Transactional
    public ShipperLocation updateShipperLocation(Order order, double lat, double lng,
                                                String shipperName, String phone) {
        if (order.getStatus() != Order.Status.SHIPPING) {
            throw new BadRequestException(
                    "Chỉ cập nhật được vị trí khi đơn đang giao (trạng thái hiện tại: "
                            + label(order.getStatus()) + ").");
        }
        if (!GeocodingService.validLat(lat) || !GeocodingService.validLng(lng)) {
            throw new BadRequestException("Toạ độ không hợp lệ.");
        }

        ShipperLocation row = shipperLocationRepository.findByOrderId(order.getId())
                .orElseGet(() -> new ShipperLocation(order, lat, lng));

        if (row.getId() != null && minIntervalSeconds > 0 && row.getUpdatedAt() != null) {
            long since = Duration.between(row.getUpdatedAt(), LocalDateTime.now()).toSeconds();
            if (since < minIntervalSeconds) {
                throw new BadRequestException(
                        "Vị trí vừa được cập nhật, vui lòng chờ " + (minIntervalSeconds - since) + " giây.");
            }
        }

        row.setLat(lat);
        row.setLng(lng);
        if (shipperName != null && !shipperName.isBlank()) {
            row.setShipperName(shipperName.trim());
        }
        if (phone != null && !phone.isBlank()) {
            row.setShipperPhone(phone.trim());
        }
        row.setUpdatedAt(LocalDateTime.now());
        return shipperLocationRepository.save(row);
    }

    /**
     * Day vi tri shipper toi mot diem tren tuyen, CHI de trinh dien.
     *
     * <p>Chi chay khi {@code tracking.simulation.enabled=true} va khong bao gio
     * duoc trinh bay nhu GPS that: {@code build()} gan co {@code simulation} va giao
     * dien phai hien nhan "Vi tri mo phong". Day la du lieu gia do nguoi van hanh
     * chu dong tao ra, khong phai du lieu do thiet bi gui ve.
     *
     * @param progress 0..1, 0 = kho, 1 = diem giao
     */
    @Transactional
    public ShipperLocation simulateShipperLocation(Order order, double progress) {
        if (!simulationEnabled) {
            throw new BadRequestException("Chế độ mô phỏng đang tắt.");
        }
        if (order.getStatus() != Order.Status.SHIPPING) {
            throw new BadRequestException("Chỉ mô phỏng được khi đơn đang giao.");
        }
        GeocodingService.Point base = shopPointOrNull();
        if (base == null || !order.hasDeliveryPoint()) {
            throw new BadRequestException(
                    "Cần có toạ độ kho và toạ độ điểm giao mới mô phỏng được.");
        }
        double t = Math.max(0, Math.min(1, progress));
        double lat = base.lat() + (order.getDeliveryLat() - base.lat()) * t;
        double lng = base.lng() + (order.getDeliveryLng() - base.lng()) * t;

        ShipperLocation row = shipperLocationRepository.findByOrderId(order.getId())
                .orElseGet(() -> new ShipperLocation(order, lat, lng));
        if (row.getShipperName() == null || row.getShipperName().isBlank()) {
            row.setShipperName("Shipper mô phỏng");
        }
        row.setLat(lat);
        row.setLng(lng);
        row.setUpdatedAt(LocalDateTime.now());
        return shipperLocationRepository.save(row);
    }

    /** Don cua mot id, nem 404 neu khong co — dung chung cho cac endpoint theo doi. */
    public void requireFound(Order order, Long id) {
        if (order == null) {
            throw new NotFoundException("Không tìm thấy đơn hàng id=" + id);
        }
    }
}
