package com.evomap.dryfood.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tinh duong di giua hai diem, dung OSRM (Open Source Routing Machine).
 *
 * <p>Vi sao can: mot duong thang tu kho den nha khach trong rat gia — no cat qua
 * song, qua toa nha — nen nhin la biet ngay la do ve chu khong phai duong that.
 * Tuyen that lay tu OSRM cho ra hinh dung dung.
 *
 * <p>Ba dieu kien thuc te da tinh den:
 * <ul>
 *   <li>OSRM cong cong hay cham va co the chet. Vi vay <b>luon co du phong</b>:
 *       loi, het gio, tra ve rac → ve duong thang va ghi {@code source=STRAIGHT}
 *       de giao dien biet ma ghi chu. Khong bao gio de ban do trong tron.
 *   <li>Moi lan khach mo trang ma goi lai la lam phien dich vu mien phi cua nguoi
 *       khac. Vi vay <b>cache theo cap diem</b> trong vai phut.
 *   <li>Tuyen khong doi trong luc khach dang xem, nen cache ngan la du.
 * </ul>
 *
 * <p>Dung {@code java.net.http.HttpClient} cua JDK, khong them thu vien.
 */
@Service
public class RouteService {

    private static final Logger log = LoggerFactory.getLogger(RouteService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final boolean enabled;
    private final String baseUrl;
    private final Duration timeout;
    private final Duration cacheTtl;

    private final HttpClient client;

    /** Cache theo cap diem. Khoa da lam tron 4 chu so de tang ty le trung. */
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    private record Cached(Route route, Instant at) {
    }

    /**
     * Mot tuyen duong.
     *
     * @param points          danh sach [lat, lng] theo thu tu di
     * @param distanceMeters  do dai (m)
     * @param durationSeconds thoi gian uoc tinh (giay)
     * @param source          "OSRM" (duong that) hoac "STRAIGHT" (du phong)
     */
    public record Route(List<double[]> points, double distanceMeters, double durationSeconds, String source) {

        public boolean isRealRoad() {
            return "OSRM".equals(source);
        }
    }

    public RouteService(
            @Value("${tracking.route.enabled:true}") boolean enabled,
            @Value("${tracking.route.base-url:https://router.project-osrm.org}") String baseUrl,
            @Value("${tracking.route.timeout-seconds:4}") int timeoutSeconds,
            @Value("${tracking.route.cache-seconds:600}") int cacheSeconds) {
        this.enabled = enabled;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
        this.cacheTtl = Duration.ofSeconds(Math.max(0, cacheSeconds));
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public boolean isAvailable() {
        return enabled && !baseUrl.isBlank();
    }

    /**
     * Tuyen giua hai diem. Khong bao gio tra ve null: khong goi duoc thi tra ve
     * duong thang, va noi goi dua vao {@code source} de biet co phai duong that.
     */
    public Route route(double fromLat, double fromLng, double toLat, double toLng) {
        if (!GeocodingService.validLat(fromLat) || !GeocodingService.validLng(fromLng)
                || !GeocodingService.validLat(toLat) || !GeocodingService.validLng(toLng)) {
            return straight(fromLat, fromLng, toLat, toLng);
        }

        String key = key(fromLat, fromLng, toLat, toLng);
        Cached hit = cache.get(key);
        if (hit != null && Duration.between(hit.at(), Instant.now()).compareTo(cacheTtl) < 0) {
            return hit.route();
        }

        Route route = isAvailable() ? fetchOsrm(fromLat, fromLng, toLat, toLng) : null;
        if (route == null) {
            route = straight(fromLat, fromLng, toLat, toLng);
            // Khong cache du phong lau: duong that co the co lai bat ky luc nao,
            // giu duong thang trong cache 10 phut la tu choi co hoi do lai.
            cache.put(key, new Cached(route, Instant.now().minusSeconds(Math.max(0, cacheTtl.toSeconds() - 60))));
        } else {
            cache.put(key, new Cached(route, Instant.now()));
        }
        return route;
    }

    private Route fetchOsrm(double fromLat, double fromLng, double toLat, double toLng) {
        try {
            // OSRM nhan lon,lat (nguoc voi thu tu lat,lng thong thuong) — nham cho
            // nay la ra tuyen dai xuong bien.
            String url = baseUrl + "/route/v1/driving/"
                    + fromLng + "," + fromLat + ";" + toLng + "," + toLat
                    + "?overview=full&geometries=geojson";

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(timeout)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("OSRM tra ve HTTP {} — dung duong thang du phong", response.statusCode());
                return null;
            }

            JsonNode root = MAPPER.readTree(response.body());
            if (!"Ok".equals(root.path("code").asText())) {
                return null;
            }
            JsonNode first = root.path("routes").path(0);
            JsonNode coords = first.path("geometry").path("coordinates");
            if (!coords.isArray() || coords.size() < 2) {
                return null;
            }

            List<double[]> points = new ArrayList<>(coords.size());
            for (JsonNode c : coords) {
                // GeoJSON tra ve [lon, lat].
                double lng = c.path(0).asDouble();
                double lat = c.path(1).asDouble();
                if (GeocodingService.validLat(lat) && GeocodingService.validLng(lng)) {
                    points.add(new double[]{lat, lng});
                }
            }
            if (points.size() < 2) {
                return null;
            }
            return new Route(points, first.path("distance").asDouble(0), first.path("duration").asDouble(0), "OSRM");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.warn("Khong lay duoc tuyen OSRM: {}", e.toString());
            return null;
        }
    }

    /** Du phong: noi thang hai diem, kem khoang cach va thoi gian uoc tinh. */
    public static Route straight(double fromLat, double fromLng, double toLat, double toLng) {
        double meters = haversineMeters(fromLat, fromLng, toLat, toLng);
        // 25 km/h: toc do trung binh trong pho cua xe may giao hang, khong phai
        // toc do duong truong. Chi la uoc tinh, giao dien phai ghi ro la uoc tinh.
        double seconds = meters / (25_000.0 / 3600.0);
        return new Route(
                List.of(new double[]{fromLat, fromLng}, new double[]{toLat, toLng}),
                meters, seconds, "STRAIGHT");
    }

    /** Khoang cach tren mat cau (m), cong thuc haversine. */
    public static double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        final double r = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    private static String key(double aLat, double aLng, double bLat, double bLng) {
        return String.format("%.4f,%.4f->%.4f,%.4f", aLat, aLng, bLat, bLng);
    }
}
