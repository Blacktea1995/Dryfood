package com.evomap.dryfood.controller;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Endpoint kiem tra song con (health check) cho Render.
 *
 * <p>Co y KHONG cham vao CSDL: day la tin hieu "tien trinh da mo cong va tra loi
 * duoc HTTP". Neu health check phu thuoc CSDL thi mot su co mang toi MySQL lam
 * Render bao dich vu chet, du web server van dang chay binh thuong.
 *
 * <p>Dung /api/health lam healthCheckPath thay vi /api/products: /api/products
 * phai truy van bang products, con endpoint nay chi doc bien moi truong.
 */
@RestController
@RequestMapping("/api/health")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class HealthController {

    /**
     * Tra trang thai toi thieu: ung dung da nhan request duoc hay chua.
     *
     * <p>Khong tra thong tin noi bo (duong dan CSDL, mat khau, ten may chu):
     * endpoint nay cong khai cho moi nguoi goi.
     */
    @GetMapping
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("service", "dryfood-backend");
        return body;
    }
}
