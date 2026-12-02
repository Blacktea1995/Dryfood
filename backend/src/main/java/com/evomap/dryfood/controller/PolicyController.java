package com.evomap.dryfood.controller;

import com.evomap.dryfood.service.BankTransferService;
import com.evomap.dryfood.service.ReturnPolicyService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chinh sach doi tra cho giao dien.
 *
 * <p>Cong khai: khach phai doc duoc chinh sach truoc khi dang nhap/dat hang.
 * Gia tri lay tu cau hinh, khong dat trong ma.
 */
@RestController
@RequestMapping("/api/policies")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class PolicyController {

    private final ReturnPolicyService returnPolicyService;
    private final BankTransferService bankTransferService;

    public PolicyController(ReturnPolicyService returnPolicyService,
                            BankTransferService bankTransferService) {
        this.returnPolicyService = returnPolicyService;
        this.bankTransferService = bankTransferService;
    }

    /** Tom tat chinh sach doi tra de hien trong modal xac nhan dat hang. */
    @GetMapping("/return")
    public ReturnPolicyService.Policy returnPolicy() {
        return returnPolicyService.policy();
    }

    /**
     * Trang thai cau hinh chuyen khoan, de checkout biet co hien lua chon khong.
     *
     * <p>Co y KHONG tra so tai khoan: day la endpoint cong khai, ai goi cung duoc.
     * So tai khoan that chi tra cho chu don qua {@code /api/orders/{id}/payment}.
     * Chua cau hinh thi giao dien an han lua chon chuyen khoan, thay vi hien mot
     * so tai khoan bia de khach chuyen tien that vao.
     */
    @GetMapping("/payment")
    public PaymentPolicy paymentPolicy() {
        return new PaymentPolicy(
                bankTransferService.isConfigured(),
                bankTransferService.isExpiryEnabled(),
                bankTransferService.expireMinutes());
    }

    /** Chinh sach thanh toan chuyen khoan cho giao dien. */
    public record PaymentPolicy(boolean bankTransferEnabled, boolean expiryEnabled, int expireMinutes) {
    }
}
