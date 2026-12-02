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

    private static final String ENDPOINT = "https://nominatim.openstreetmap.org/search";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Nominatim: toi da 1 yeu cau moi giay. De 1100ms cho an toan. */
    private static final long MIN_INTERVAL_MS = 1100L;

    private final boolean enabled;
    private final String userAgent;
    private final String email;
    private final Duration timeout;

    private final HttpClient client;
    private final Object lock = new Object();
    private Instant lastCall = Instant.EPOCH;

    public GeocodingService(
            @Value("${tracking.geocode.enabled:true}") boolean enabled,
            @Value("${tracking.geocode.user-agent:}") String userAgent,
            @Value("${tracking.geocode.email:}") String email,
            @Value("${tracking.geocode.timeout-seconds:5}") int timeoutSeconds) {
        this.enabled = enabled;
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
            String url = ENDPOINT + "?format=jsonv2&limit=1&countrycodes=vn&q=" + q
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
