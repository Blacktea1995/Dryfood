package com.evomap.dryfood.config;

import com.evomap.dryfood.exception.UnauthorizedException;
import com.evomap.dryfood.model.AuthToken;
import com.evomap.dryfood.model.User;
import com.evomap.dryfood.repository.AuthTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.LocalDateTime;

/**
 * Xac thuc + phan quyen cho /api/**:
 * - /api/auth/** : cong khai (khong can token)
 * - GET /api/products : cong khai (khach chua dang nhap van xem duoc)
 * - /api/customers/**, /api/dashboard/** : chi admin
 * - POST/PUT/DELETE /api/products/**, PUT/DELETE /api/orders/** : chi admin
 * - Con lai: can dang nhap (Bearer token)
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String USER_ATTR = "user";

    private final AuthTokenRepository authTokenRepository;

    public AuthInterceptor(AuthTokenRepository authTokenRepository) {
        this.authTokenRepository = authTokenRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        // Cong khai: register + login
        if (path.equals("/api/auth/register") || path.equals("/api/auth/login")) {
            return true;
        }

        // Cong khai: health check cho Render. Khong can token va khong cham CSDL,
        // de nen tang biet tien trinh da mo cong du CSDL dang co su co.
        if (method.equals("GET") && path.startsWith("/api/health")) {
            return true;
        }

        // Cong khai: xem danh sach san pham, danh gia, va goi y san pham lien quan
        // (store khach hang, ke ca chua dang nhap van xem duoc)
        if (method.equals("GET") && (path.startsWith("/api/products")
                || path.startsWith("/api/reviews")
                || path.startsWith("/api/policies")
                || path.equals("/api/analytics/recommend"))) {
            return true;
        }

        // Cong khai: assistant chat (tra san pham, FAQ) — co token thi tra cuu đon cua chinh user
        if (method.equals("GET") && path.startsWith("/api/assistant/")) {
            String auth = request.getHeader("Authorization");
            if (auth != null && auth.startsWith("Bearer ") && !auth.substring(7).trim().isEmpty()) {
                try {
                    User u = authenticate(request);
                    request.setAttribute(USER_ATTR, u);
                } catch (UnauthorizedException ignore) {
                    // Token het han/khong hop le: van cho phép như khách, chỉ tra cứu công khai
                }
            }
            return true;
        }

        // Cong khai co token tuy chon: goi y ma giam gia va kiem tra ma nhap tay.
        // Khach chua dang nhap van phai thay duoc ma chung, con co token thi he
        // thong moi biet hang tai khoan de goi y ma danh rieng.
        boolean voucherOptionalAuth = (method.equals("GET") && path.equals("/api/vouchers/suggestions"))
                || (method.equals("POST") && path.equals("/api/vouchers/validate"));
        if (voucherOptionalAuth) {
            String auth = request.getHeader("Authorization");
            if (auth != null && auth.startsWith("Bearer ") && !auth.substring(7).trim().isEmpty()) {
                try {
                    request.setAttribute(USER_ATTR, authenticate(request));
                } catch (UnauthorizedException ignore) {
                    // Token het han: coi nhu khach chua dang nhap, chi thay ma chung
                }
            }
            return true;
        }

        // Cac API con lai can dang nhap (gom ca /api/auth/me, /api/auth/logout)
        User user = authenticate(request);

        // Goi y san pham lien quan: khach hang da dang nhap cung xem duoc (trang chi tiet san pham)
        boolean recommendPath = method.equals("GET") && path.equals("/api/analytics/recommend");

        // Hai thao tac doi soat tien chi danh cho nhan vien. POST vao /api/orders/**
        // mac dinh khong bi chan (khach can dat hang), nen phai liet ke rieng o day,
        // neu khong khach se tu xac nhan duoc don da thanh toan.
        boolean paymentReconcile = method.equals("POST")
                && (path.endsWith("/payment-confirm") || path.endsWith("/payment-reject"));

        // Vi tri nguoi giao hang: chi nhan vien duoc ghi. Neu de mo, bat ky khach
        // nao cung day duoc vi tri gia len ban do cua don nguoi khac.
        boolean shipperLocationWrite = method.equals("POST")
                && (path.endsWith("/shipper-location") || path.endsWith("/simulate-shipper"));

        // Xac nhan don hang: chi nhan vien. POST vao /api/orders/** mac dinh khong bi
        // chan vi khach can dat hang, nen phai liet ke rieng. Khach ma tu xac nhan
        // duoc don thi don tu nhay sang "Dang giao" va tu thanh "Da giao" — huy don
        // cung khong con duoc nua.
        //
        // So sanh "/confirm" chu khong phai "confirm": "/api/orders/5/payment-confirm"
        // cung chua chuoi con "confirm", dung endsWith("-confirm") thi khong dinh.
        boolean confirmOrder = method.equals("POST") && path.endsWith("/confirm");

        // Admin-only areas
        boolean adminArea = paymentReconcile
                || confirmOrder
                || shipperLocationWrite
                || path.startsWith("/api/customers")
                || path.startsWith("/api/dashboard")
                || path.startsWith("/api/export")
                || (path.startsWith("/api/analytics") && !recommendPath)
                || (path.startsWith("/api/vouchers") && !method.equals("GET"))
                || (path.startsWith("/api/products") && !method.equals("GET"))
                || (path.startsWith("/api/orders") && (method.equals("PUT") || method.equals("DELETE")));

        if (adminArea && user.getRole() != User.Role.ADMIN) {
            throw new UnauthorizedException("Khong co quyen truy cap (can tai khoan admin)");
        }

        request.setAttribute(USER_ATTR, user);
        return true;
    }

    private User authenticate(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new UnauthorizedException("Vui long dang nhap (thieu token)");
        }
        String token = auth.substring(7).trim();
        if (token.isEmpty()) {
            throw new UnauthorizedException("Vui long dang nhap (token rong)");
        }

        AuthToken authToken = authTokenRepository.findByToken(token)
                .orElseThrow(() -> new UnauthorizedException("Phien dang nhap khong hop le hoac da het han"));

        if (authToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            authTokenRepository.delete(authToken);
            throw new UnauthorizedException("Phien dang nhap da het han");
        }

        return authToken.getUser();
    }
}
