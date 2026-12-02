package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Tính khoảng cách đường đi và thời gian giao dự kiến (ETA) cho một đơn.
 *
 * <h2>Thứ tự ưu tiên nguồn khoảng cách</h2>
 * <ol>
 *   <li><b>ROUTE</b> — quãng đường thật từ OSRM ({@link RouteService}). Đây là con
 *       số đúng nhất: đường bộ thật, không cắt qua sông hay toà nhà.</li>
 *   <li><b>STRAIGHT</b> — đường chim bay (haversine) khi dịch vụ dẫn đường không
 *       dùng được. Nhỏ hơn thực tế, nên giao diện phải nói rõ đây là ước tính.</li>
 *   <li><b>FALLBACK</b> — không có toạ độ nào cả. Dùng
 *       {@code delivery.fallback-minutes} của cấu hình và <b>không</b> bịa ra một
 *       con số km.</li>
 * </ol>
 *
 * <h2>Công thức</h2>
 * <pre>
 *   thời gian đi đường = khoảng cách / tốc độ          (delivery.speed-kmh)
 *   ETA                = thời gian chuẩn bị + đi đường  (delivery.prep-minutes)
 *   ETA                >= delivery.min-minutes
 * </pre>
 *
 * <p>Không dùng {@code duration} của OSRM: OSRM tính theo tốc độ lưu lượng thực
 * tế của đường, còn cửa hàng cần một con số cố định, giải thích được với khách và
 * chỉnh được bằng cấu hình ("Các thông số phải dễ dàng điều chỉnh").
 *
 * <p>Toạ độ kho lấy từ {@code delivery.warehouse.lat/lng}. Chưa cấu hình thì
 * geocode địa chỉ kho một lần rồi ghi nhớ trong bộ nhớ. Cả hai đều không có thì
 * trả về FALLBACK — <b>không</b> bịa toạ độ.
 */
@Service
public class DeliveryEstimateService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryEstimateService.class);

    /** Nguồn của con số khoảng cách, ghi xuống {@code orders.estimate_source}. */
    public enum Source {
        /** Quãng đường thật từ dịch vụ dẫn đường. */
        ROUTE,
        /** Đường chim bay khi dịch vụ dẫn đường không dùng được. */
        STRAIGHT,
        /** Không có toạ độ: dùng thời gian mặc định của cấu hình. */
        FALLBACK
    }

    /**
     * Kết quả tính cho một đơn.
     *
     * @param distanceKm   km, hoặc null khi không có toạ độ nào
     * @param minutes      số phút giao dự kiến, luôn &gt;= {@code delivery.min-minutes}
     * @param source       nguồn của con số
     * @param warehouse    địa chỉ kho đã dùng (chụp lại vào đơn)
     */
    public record Estimate(Double distanceKm, int minutes, Source source, String warehouseAddress) {

        /** Nhãn tiếng Việt để giao diện nói thật về độ tin cậy của con số. */
        public String sourceLabel() {
            return switch (source) {
                case ROUTE -> "Quãng đường thực tế";
                case STRAIGHT -> "Ước tính theo đường chim bay";
                case FALLBACK -> "Ước tính theo thời gian mặc định";
            };
        }
    }

    private final GeocodingService geocodingService;
    private final RouteService routeService;

    private final String warehouseAddress;
    private final Double warehouseLat;
    private final Double warehouseLng;
    private final int prepMinutes;
    private final double speedKmh;
    private final int minMinutes;
    private final int fallbackMinutes;

    /** Toạ độ kho sau khi geocode, nhớ lại để không gọi lại dịch vụ mỗi đơn. */
    private volatile GeocodingService.Point cachedWarehouse;

    /** Sau khi geocode kho that bai, cho den luc nay moi thu lai. */
    private volatile Instant geocodeRetryAfter = Instant.EPOCH;

    /** Bao lau thi thu geocode kho lai sau mot lan that bai. */
    private static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(10);

    public DeliveryEstimateService(
            GeocodingService geocodingService,
            RouteService routeService,
            @Value("${delivery.warehouse.address:}") String warehouseAddress,
            @Value("${delivery.warehouse.lat:}") String warehouseLat,
            @Value("${delivery.warehouse.lng:}") String warehouseLng,
            @Value("${delivery.prep-minutes:5}") int prepMinutes,
            @Value("${delivery.speed-kmh:27}") double speedKmh,
            @Value("${delivery.min-minutes:5}") int minMinutes,
            @Value("${delivery.fallback-minutes:30}") int fallbackMinutes) {
        this.geocodingService = geocodingService;
        this.routeService = routeService;
        this.warehouseAddress = warehouseAddress == null ? "" : warehouseAddress.trim();
        this.warehouseLat = parseCoordinate(warehouseLat, -90, 90);
        this.warehouseLng = parseCoordinate(warehouseLng, -180, 180);
        this.prepMinutes = Math.max(0, prepMinutes);
        this.speedKmh = speedKmh > 0 ? speedKmh : 27;
        this.minMinutes = Math.max(1, minMinutes);
        this.fallbackMinutes = Math.max(this.minMinutes, fallbackMinutes);
    }

    /**
     * Đọc toạ độ từ cấu hình. Giá trị sai bị coi như chưa cấu hình và ghi log —
     * một dòng gõ nhầm trong application.properties không được làm ứng dụng chết.
     */
    private static Double parseCoordinate(String raw, double min, double max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            double v = Double.parseDouble(raw.trim());
            if (v < min || v > max) {
                log.warn("[DeliveryEstimate] Toa do kho ngoai pham vi: {}", raw);
                return null;
            }
            return v;
        } catch (NumberFormatException e) {
            log.warn("[DeliveryEstimate] Toa do kho khong phai so: {}", raw);
            return null;
        }
    }

    /** Địa chỉ kho đang cấu hình (có thể rỗng nếu chưa cấu hình). */
    public String warehouseAddress() {
        return warehouseAddress;
    }

    /**
     * Toa do kho de ve len ban do theo doi don, hoac null neu chua xac dinh duoc.
     *
     * <p>Dung chung mot nguon voi phan tinh khoang cach: kho o dau thi tinh tu do va
     * cung ve o do. Hai noi lay hai toa do khac nhau la mot loi khong the phat hien
     * bang mat thuong.
     */
    public GeocodingService.Point warehousePointOrNull() {
        return warehousePoint();
    }

    /**
     * Geocode san toa do kho, goi mot lan luc ung dung khoi dong.
     *
     * <p>Vi sao can: lan geocode dau tien chay tren luong cua mot yeu cau HTTP that
     * va co the mat 30-50 giay voi mang cham. Neu de no roi vao luot xem dau tien
     * cua khach thi khach phai cho, va neu timeout thi don roi ve FALLBACK ngay
     * truoc mat ho. Ham nong truoc dua viec do ra khoi duong nguoi dung.
     *
     * <p>Chay nen, khong chan khoi dong, va moi loi deu bi nuot: mang hong luc bat
     * may khong duoc lam ung dung khong len.
     */
    public void warmUpWarehouse() {
        if (warehouseLat != null && warehouseLng != null) {
            return;
        }
        Thread t = new Thread(() -> {
            try {
                GeocodingService.Point p = warehousePoint();
                if (p != null) {
                    log.info("[DeliveryEstimate] Toa do kho san sang: {},{}", p.lat(), p.lng());
                } else {
                    log.warn("[DeliveryEstimate] Chua geocode duoc toa do kho '{}'; "
                            + "ban do se thieu diem lay hang cho toi khi cau hinh "
                            + "delivery.warehouse.lat/lng hoac mang hoat dong tro lai", warehouseAddress);
                }
            } catch (Exception e) {
                log.warn("[DeliveryEstimate] Ham nong toa do kho that bai: {}", e.toString());
            }
        }, "warehouse-geocode-warmup");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Toạ độ kho, geocode một lần nếu cấu hình chưa có toạ độ.
     *
     * <p>Thành công thì nhớ luôn. Thất bại cũng nhớ, nhưng chỉ trong
     * {@link #RETRY_AFTER_FAILURE}: nếu không, mỗi lần khách mở trang theo dõi lại
     * gọi 3 lần geocode, và với trần 1 yêu cầu/giây của Nominatim thì trang của họ
     * chậm thêm vài giây chỉ vì một việc đã biết là thất bại. Hết thời gian chờ
     * thì thử lại, phòng khi mạng đã hoạt động trở lại.
     */
    private GeocodingService.Point warehousePoint() {
        if (warehouseLat != null && warehouseLng != null) {
            return new GeocodingService.Point(warehouseLat, warehouseLng);
        }
        GeocodingService.Point hit = cachedWarehouse;
        if (hit != null) {
            return hit;
        }
        if (warehouseAddress.isBlank()) {
            return null;
        }
        if (Instant.now().isBefore(geocodeRetryAfter)) {
            return null;
        }
        GeocodingService.Point found = geocodingService.geocodeBestEffort(warehouseAddress).orElse(null);
        if (found == null) {
            geocodeRetryAfter = Instant.now().plus(RETRY_AFTER_FAILURE);
        }
        if (found != null) {
            cachedWarehouse = found;
            log.info("[DeliveryEstimate] Da geocode kho '{}' -> {},{}", warehouseAddress, found.lat(), found.lng());
        }
        return found;
    }

    /**
     * Tính khoảng cách và ETA cho một đơn.
     *
     * <p>Điểm giao lấy theo thứ tự: toạ độ đã lưu trên đơn (khách chọn trên bản đồ
     * hoặc lần tính trước), rồi geocode {@code deliveryAddress}. Không có gì thì
     * FALLBACK.
     */
    public Estimate estimate(Order order) {
        if (order == null) {
            return new Estimate(null, fallbackMinutes, Source.FALLBACK, warehouseAddress);
        }

        GeocodingService.Point from = warehousePoint();
        GeocodingService.Point to = deliveryPoint(order);

        if (from == null || to == null) {
            return new Estimate(null, fallbackMinutes, Source.FALLBACK, warehouseAddress);
        }

        RouteService.Route route = routeService.route(from.lat(), from.lng(), to.lat(), to.lng());
        double distanceKm = route.distanceMeters() / 1000.0;
        Source source = route.isRealRoad() ? Source.ROUTE : Source.STRAIGHT;
        int minutes = minutesFor(distanceKm);
        return new Estimate(round1(distanceKm), minutes, source,
                warehouseAddress.isBlank() ? null : warehouseAddress);
    }

    /**
     * Điểm giao của đơn: toạ độ đã có, nếu chưa thì geocode địa chỉ giao.
     *
     * <p>Chỉ geocode khi đơn đã có địa chỉ dạng chuỗi. Địa chỉ trống thì không gọi
     * dịch vụ ngoài để rồi nhận về rỗng.
     */
    private GeocodingService.Point deliveryPoint(Order order) {
        if (order.hasDeliveryPoint()) {
            return new GeocodingService.Point(order.getDeliveryLat(), order.getDeliveryLng());
        }
        String address = order.getDeliveryAddress();
        if (address == null || address.isBlank()) {
            address = order.getCustomer() == null ? null : order.getCustomer().getAddress();
        }
        if (address == null || address.isBlank()) {
            return null;
        }
        return geocodingService.geocodeBestEffort(address).orElse(null);
    }

    /**
     * Số phút giao dự kiến từ số km.
     *
     * <p>Làm tròn lên: hẹn 18 phút mà đi 18,4 phút thì khách đã thấy trễ. Làm tròn
     * lên đổi lại đúng một phút đệm, không đáng kể với trải nghiệm.
     */
    public int minutesFor(double distanceKm) {
        long travelMinutes = (long) Math.ceil(distanceKm / speedKmh * 60.0);
        long total = prepMinutes + travelMinutes;
        return (int) Math.max(minMinutes, total);
    }

    /** Mốc thời gian giao dự kiến tính từ lúc bắt đầu giao. */
    public LocalDateTime estimatedArrival(LocalDateTime start, int minutes) {
        return start.plusMinutes(Math.max(minMinutes, minutes));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
