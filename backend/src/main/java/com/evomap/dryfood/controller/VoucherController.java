package com.evomap.dryfood.controller;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.User;
import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.service.RateLimiter;
import com.evomap.dryfood.service.VoucherService;
import com.evomap.dryfood.service.VoucherTierService;
import com.evomap.dryfood.service.VoucherSuggestionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/vouchers")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class VoucherController {

    private final VoucherService voucherService;
    private final VoucherSuggestionService suggestionService;
    private final VoucherTierService tierService;
    private final RateLimiter rateLimiter;

    public VoucherController(VoucherService voucherService,
                             VoucherSuggestionService suggestionService,
                             VoucherTierService tierService,
                             RateLimiter rateLimiter) {
        this.voucherService = voucherService;
        this.suggestionService = suggestionService;
        this.tierService = tierService;
        this.rateLimiter = rateLimiter;
    }

    /**
     * Goi y ma giam gia cho gio hang hien tai, tach hai nhom:
     * "Danh rieng cho ban" (theo hang tai khoan) va "Khuyen mai chung".
     *
     * <p>Cong khai: khach chua dang nhap van thay ma chung, kem co {@code signedIn=false}
     * de giao dien moi dang nhap xem uu dai rieng.
     */
    @GetMapping("/suggestions")
    public VoucherSuggestionService.SuggestionResult suggestions(
            @RequestParam(required = false) Double orderTotal,
            @RequestParam(required = false) String paymentMethod,
            @RequestAttribute(value = "user", required = false) User user) {
        Long customerId = user == null ? null : user.getCustomerId();
        double total = orderTotal == null ? 0 : Math.max(0, orderTotal);
        Order.PaymentMethod method = parsePaymentMethod(paymentMethod);
        return suggestionService.suggest(customerId, total, method);
    }

    /**
     * Kiem tra mot ma nhap tay voi gio hang, tra ve so tien giam hoac ly do.
     *
     * <p>Co gioi han tan suat de chan do ma: ma bi doan lien tuc se bi tu choi
     * tam thoi truoc khi tim ra.
     */
    @PostMapping("/validate")
    public VoucherSuggestionService.Suggestion validate(
            @RequestBody ValidateRequest body,
            @RequestAttribute(value = "user", required = false) User user,
            jakarta.servlet.http.HttpServletRequest http) {
        String key = user != null && user.getCustomerId() != null
                ? "user:" + user.getCustomerId()
                : "ip:" + clientIp(http);
        rateLimiter.check("voucher-validate", key);

        if (body == null || body.code() == null || body.code().isBlank()) {
            throw new BadRequestException("Vui lòng nhập mã giảm giá");
        }
        double total = Math.max(0, body.orderTotal());

        Voucher voucher = voucherService.findByCode(body.code()).orElseThrow(
                () -> new BadRequestException("Mã giảm giá không tồn tại"));

        Long customerId = user == null ? null : user.getCustomerId();
        Order.PaymentMethod method = parsePaymentMethod(body.paymentMethod());

        // Ma danh rieng cho hang khac: coi nhu khong ton tai, khong tiet lo su ton tai.
        if (!suggestionService.isVisibleTo(voucher, tierService.tierOf(customerId))) {
            throw new BadRequestException("Mã giảm giá không tồn tại");
        }
        return suggestionService.evaluate(voucher, customerId, total, method);
    }

    public record ValidateRequest(String code, double orderTotal, String paymentMethod) {
    }

    private static Order.PaymentMethod parsePaymentMethod(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Order.PaymentMethod.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null; // gia tri la: bo qua dieu kien phuong thuc, khong nem loi
        }
    }

    private static String clientIp(jakarta.servlet.http.HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    @GetMapping
    public java.util.List<Voucher> list(@RequestAttribute("user") User user) {
        return voucherService.findAll();
    }

    /** Tinh so tien giam chinh xac cho mot tong don (dung de xem truoc o checkout). */
    @GetMapping("/discount")
    public Map<String, Object> previewDiscount(@RequestParam String code,
                                               @RequestParam double orderTotal) {
        double discount = voucherService.applyDiscount(code, orderTotal);
        return Map.of("code", code == null ? "" : code.toUpperCase(),
                "discount", discount,
                "finalTotal", Math.max(0, orderTotal - discount));
    }

    @PostMapping
    public ResponseEntity<Voucher> create(@Valid @RequestBody Voucher voucher,
                                          @RequestAttribute("user") User user) {
        requireAdmin(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(voucherService.create(voucher));
    }

    @PutMapping("/{id}")
    public Voucher update(@PathVariable Long id, @Valid @RequestBody Voucher voucher,
                          @RequestAttribute("user") User user) {
        requireAdmin(user);
        return voucherService.update(id, voucher);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @RequestAttribute("user") User user) {
        requireAdmin(user);
        voucherService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private void requireAdmin(User user) {
        if (user.getRole() != User.Role.ADMIN) {
            throw new com.evomap.dryfood.exception.UnauthorizedException("Can tai khoan admin");
        }
    }
}