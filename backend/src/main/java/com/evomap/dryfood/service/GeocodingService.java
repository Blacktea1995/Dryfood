package com.evomap.dryfood.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Doi dia chi giao hang thanh toa do, dung Nominatim cua OpenStreetMap.
 *
 * <p>Ba rang buoc cua dich vu mien phi nay, va cach xu ly:
 * <ol>
 *   <li>Nominatim <b>yeu cau</b> User-Agent nhan dien duoc ung dung — khong co thi
 *       bi chan. Vi vay khong co gia tri mac dinh trong ma: cau hinh phai co.
 *   <li>Toi da <b>1 yeu cau/giay</b>. Ta tu gian nhip bang cach ghi lai lan goi
 *       truoc va cho du 1 giay. Khong lam vay la bi chan IP, va ca tinh nang chet
 *       ma khong co thong bao gi.
 *   <li>Chat luong geocode cho dia chi Viet Nam khong cao. Vi vay day la buoc
 *       <b>khong bat buoc thanh cong</b>: that bai thi tra ve rong, don hang van tao
 *       binh thuong, giao dien chi khong ve duoc ban do.
 * </ol>
 *
 * <p>Goi mang chay bang {@code java.net.http.HttpClient} cua JDK: khong them thu vien,
 * khong keo them dependency vao du an chi de goi mot API tra JSON don gian.
 */
@Service
public class GeocodingService {

    private static final Logger log = LoggerFactory.getLogger(GeocodingService.class);

    /** Mac dinh cua Nominatim; ghi de duoc bang {@code tracking.geocode.base-url}. */
    private static final String DEFAULT_ENDPOINT = "https://nominatim.openstreetmap.org/search";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Nominatim: toi da 1 yeu cau moi giay. De 1100ms cho an toan. */
    private static final long MIN_INTERVAL_MS = 1100L;

    /** So bien the toi da cua mot dia chi, tranh giu request cua khach qua lau. */
    private static final int MAX_VARIANTS = 3;

    private final String endpoint;
    private final boolean enabled;
    private final String userAgent;
    private final String email;
    private final Duration timeout;

    private final HttpClient client;
    private final Object lock = new Object();
    private Instant lastCall = Instant.EPOCH;

    /**
     * Dung endpoint mac dinh cua Nominatim. Danh cho test va cho ma cu: khong co
     * cau hinh nao thi khong ai can nap cau hinh.
     */
    public GeocodingService(boolean enabled, String userAgent, String email, int timeoutSeconds) {
        this(enabled, userAgent, email, timeoutSeconds, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public GeocodingService(
            @Value("${tracking.geocode.enabled:true}") boolean enabled,
            @Value("${tracking.geocode.user-agent:}") String userAgent,
            @Value("${tracking.geocode.email:}") String email,
            @Value("${tracking.geocode.timeout-seconds:20}") int timeoutSeconds,
            @Value("${tracking.geocode.base-url:}") String baseUrl) {
        this.enabled = enabled;
        this.endpoint = (baseUrl == null || baseUrl.isBlank())
                ? DEFAULT_ENDPOINT : baseUrl.trim();
        this.userAgent = userAgent == null ? "" : userAgent.trim();
        this.email = email == null ? "" : email.trim();
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** Dang bat va da du thong tin de goi? Thieu User-Agent thi coi nhu tat. */
    public boolean isAvailable() {
        return enabled && !userAgent.isBlank();
    }

    /** Mot diem tren ban do. */
    public record Point(double lat, double lng) {
    }

    /**
     * Geocode mot dia chi. Tra ve rong khi tat, thieu cau hinh, khong tim thay,
     * hoac loi mang — khong bao gio nem ra ngoai, vi geocode hong khong duoc lam
     * hong viec dat hang.
     */
    public Optional<Point> geocode(String address) {
        if (!isAvailable() || address == null || address.isBlank()) {
            return Optional.empty();
        }
        try {
            waitForRateLimit();

            String q = URLEncoder.encode(address.trim(), StandardCharsets.UTF_8);
            String url = endpoint + "?format=jsonv2&limit=1&countrycodes=vn&q=" + q
                    + (email.isBlank() ? "" : "&email=" + URLEncoder.encode(email, StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Geocode tra ve HTTP {} cho dia chi '{}'", response.statusCode(), address);
                return Optional.empty();
            }

            JsonNode root = MAPPER.readTree(response.body());
            if (!root.isArray() || root.isEmpty()) {
                return Optional.empty();
            }
            JsonNode first = root.get(0);
            double lat = Double.parseDouble(first.path("lat").asText(""));
            double lng = Double.parseDouble(first.path("lon").asText(""));
            if (!validLat(lat) || !validLng(lng)) {
                return Optional.empty();
            }
            return Optional.of(new Point(lat, lng));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            // Mang ngoai, DNS, JSON hong: chi ghi log. Khong co toa do thi ban do
            // khong hien, con don hang van phai tao duoc.
            log.warn("Khong geocode duoc dia chi '{}': {}", address, e.toString());
            return Optional.empty();
        }
    }

    /**
     * Geocode mot dia chi, chiu kho thu cac bien the rut gon truoc khi bo cuoc.
     *
     * <p>Du lieu cua Nominatim cho Viet Nam thieu rat nhieu so nha va ten phuong moi.
     * Do dia chi day du kieu "12 Nguyen Van Bao, Phuong 4, Go Vap, Thanh pho Ho Chi
     * Minh, Viet Nam" thi tra ve rong, nhung cung dia chi do khi bo cap phuong/quan
     * lai ra dung toa do cua duong. Vi vay thu tu cu the dan den khaiquat, dung ket
     * qua dau tien tim duoc.
     *
     * <p>Day van la du doan: khi chi con ten duong thi toa do la diem tren duong chu
     * khong phai so nha. Nguoi goi phai noi ro do tin cay cho nguoi dung, va
     * {@link DeliveryEstimateService} lam viec do qua {@code estimateSource}.
     */
    public Optional<Point> geocodeBestEffort(String address) {
        if (!isAvailable() || address == null || address.isBlank()) {
            return Optional.empty();
        }
        for (String candidate : addressVariants(address)) {
            Optional<Point> hit = geocode(candidate);
            if (hit.isPresent()) {
                if (!candidate.equals(address.trim())) {
                    log.info("Geocode dia chi day du that bai, dung bien the '{}'", candidate);
                }
                return hit;
            }
        }
        return Optional.empty();
    }

    /**
     * Cac bien the cua mot dia chi, tu cu the den khaiquat.
     *
     * <p>Luon giu phan dau (so nha + ten duong) vi do moi la thu dinh vi duoc, roi
     * bot dan cac cap hanh chinh o giua. Toi da {@value #MAX_VARIANTS} lan thu de
     * mot dia chi xau khong giu request cua nguoi dung qua lau.
     */
    static java.util.List<String> addressVariants(String address) {
        java.util.List<String> variants = new java.util.ArrayList<>(MAX_VARIANTS);
        if (address == null || address.isBlank()) {
            return variants;
        }
        // Tach theo dau phay va tu chuan hoa khoang trang: khong dung regex de khoi
        // phai viet chuoi escape long nhau, va de doc hon.
        java.util.List<String> parts = new java.util.ArrayList<>();
        for (String part : address.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                parts.add(t);
            }
        }
        String full = String.join(", ", parts);
        variants.add(full);
        if (parts.size() > 3) {
            // Giu phan dau + 2 cap cuoi (tinh/thanh pho + quoc gia).
            addVariant(variants, parts.get(0) + ", " + parts.get(parts.size() - 2) + ", " + parts.get(parts.size() - 1));
        }
        if (parts.size() > 2) {
            // Giu phan dau + cap cuoi.
            addVariant(variants, parts.get(0) + ", " + parts.get(parts.size() - 1));
        }
        return variants;
    }

    private static void addVariant(java.util.List<String> variants, String candidate) {
        if (variants.size() < MAX_VARIANTS && !variants.contains(candidate)) {
            variants.add(candidate);
        }
    }

    private void waitForRateLimit() {
        synchronized (lock) {
            long since = Duration.between(lastCall, Instant.now()).toMillis();
            if (since < MIN_INTERVAL_MS) {
                try {
                    Thread.sleep(MIN_INTERVAL_MS - since);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            lastCall = Instant.now();
        }
    }

    public static boolean validLat(double lat) {
        return lat >= -90.0 && lat <= 90.0;
    }

    public static boolean validLng(double lng) {
        return lng >= -180.0 && lng <= 180.0;
    }
}
