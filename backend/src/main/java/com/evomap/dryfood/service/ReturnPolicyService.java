package com.evomap.dryfood.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Chinh sach doi tra lay tu cau hinh.
 *
 * <p>Khong dat so lieu trong ma. Moi gia tri (so ngay, dieu kien, quy trinh,
 * phien ban) doc tu {@code app.return-policy.*} trong application.properties hoac
 * bien moi truong. Neu cau hinh de trong, tra ve chuoi "Đang cập nhật" de giao dien
 * khong bao gio hien mot chinh sach bia ra.
 *
 * <p>Phien ban chinh sach duoc luu kem tung don hang, nen khi chinh sach thay doi,
 * don cu van chung minh duoc khach da dong y phien ban nao.
 */
@Service
public class ReturnPolicyService {

    /** Gia tri hien thi khi cau hinh chua duoc dat. */
    public static final String NOT_CONFIGURED = "Đang cập nhật";

    private final String version;
    private final String days;
    private final String condition;
    private final String process;

    public ReturnPolicyService(
            @Value("${app.return-policy.version:}") String version,
            @Value("${app.return-policy.days:}") String days,
            @Value("${app.return-policy.condition:}") String condition,
            @Value("${app.return-policy.process:}") String process) {
        this.version = blankToDefault(version);
        this.days = blankToDefault(days);
        this.condition = blankToDefault(condition);
        this.process = blankToDefault(process);
    }

    private static String blankToDefault(String value) {
        return (value == null || value.isBlank()) ? NOT_CONFIGURED : value.trim();
    }

    /** Phien ban chinh sach, vd "2026-01". Luu vao tung don hang. */
    public String version() {
        return version;
    }

    /**
     * True khi chinh sach da duoc cau hinh that.
     *
     * <p>Dung de canh bao ro rang thay vi lang le hien mot chinh sach rong.
     */
    public boolean isConfigured() {
        return !NOT_CONFIGURED.equals(version)
                && !NOT_CONFIGURED.equals(days)
                && !NOT_CONFIGURED.equals(condition);
    }

    /**
     * Tom tat chinh sach cho modal xac nhan truoc khi dat hang.
     *
     * <p>Khong tra ve HTML: giao dien tu trinh bay, tranh loi XSS va de dinh dang.
     */
    public Policy policy() {
        return new Policy(version, days, condition, process, isConfigured());
    }

    public record Policy(String version, String days, String condition, String process, boolean configured) {
    }
}
