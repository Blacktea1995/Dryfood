package com.evomap.dryfood.controller;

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

    public PolicyController(ReturnPolicyService returnPolicyService) {
        this.returnPolicyService = returnPolicyService;
    }

    /** Tom tat chinh sach doi tra de hien trong modal xac nhan dat hang. */
    @GetMapping("/return")
    public ReturnPolicyService.Policy returnPolicy() {
        return returnPolicyService.policy();
    }
}
