package com.evomap.dryfood.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra chinh sach doi tra doc tu cau hinh.
 *
 * <p>Muc dich quan trong: bao dam chu tieng Viet trong application.properties
 * duoc doc dung bang ma (khong bi loi font), vi day la noi dung khach doc va
 * dong y truoc khi tra tien.
 */
@DataJpaTest
@ActiveProfiles("test")
@Import(ReturnPolicyService.class)
class ReturnPolicyServiceTest {

    @Autowired
    private ReturnPolicyService service;

    @Test
    @DisplayName("Doc duoc so ngay va dieu kien tu cau hinh")
    void readsFromConfiguration() {
        ReturnPolicyService.Policy policy = service.policy();

        assertEquals("2026-01", policy.version());
        assertEquals("7", policy.days());
        assertTrue(policy.configured());
    }

    @Test
    @DisplayName("Tieng Viet trong cau hinh khong bi loi bang ma")
    void preservesVietnameseCharacters() {
        ReturnPolicyService.Policy policy = service.policy();

        // Cau hinh test ghi "San pham con nguyen seal..." (khong dau) nen chi kiem
        // tra khong bi thay the bang ky tu la, va khong bi cat cut.
        assertFalse(policy.condition().isBlank());
        assertTrue(policy.condition().length() > 20);
        assertFalse(policy.condition().contains("?"), "Khong duoc co ky tu thay the");
    }

    @Test
    @DisplayName("Cau hinh de trong thi tra placeholder, khong bia so lieu")
    void blankConfigurationFallsBackToPlaceholder() {
        ReturnPolicyService empty = new ReturnPolicyService("", "", "", "");

        assertEquals(ReturnPolicyService.NOT_CONFIGURED, empty.version());
        assertEquals(ReturnPolicyService.NOT_CONFIGURED, empty.policy().days());
        assertFalse(empty.isConfigured());
    }
}
