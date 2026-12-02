package com.evomap.dryfood.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Bao dam noi dung tieng Viet trong application.properties duoc doc dung.
 *
 * <p>Day khong phai chi tiet vun vat: dinh dang .properties co the bi doc theo
 * ISO-8859-1 tuy thuoc cach nap, va neu sai thi modal chinh sach hien ra chu
 * loi font ngay truoc mat khach khi ho bam thanh toan. Test nay doc file that
 * bang dung bo nap cua Spring Boot va so sanh tung ky tu.
 */
class ApplicationPropertiesEncodingTest {

    @Test
    @DisplayName("Chinh sach doi tra trong application.properties khong bi loi bang ma")
    void returnPolicyTextIsReadable() throws Exception {
        PropertiesPropertySourceLoader loader = new PropertiesPropertySourceLoader();
        List<PropertySource<?>> sources = loader.load("application",
                new ClassPathResource("application.properties"));

        String condition = null;
        String process = null;
        for (PropertySource<?> source : sources) {
            Object c = source.getProperty("app.return-policy.condition");
            Object p = source.getProperty("app.return-policy.process");
            if (c != null) {
                condition = c.toString();
            }
            if (p != null) {
                process = p.toString();
            }
        }

        assertNotNull(condition, "Phai doc duoc app.return-policy.condition");
        assertNotNull(process, "Phai doc duoc app.return-policy.process");

        // So sanh voi chuoi tieng Viet viet dung dau.
        assertEquals(
                "Sản phẩm còn nguyên seal, còn hóa đơn, lỗi do nhà sản xuất hoặc giao sai mặt hàng.",
                condition,
                "Noi dung chinh sach bi loi bang ma - khach se doc sai");
        assertEquals(
                "Liên hệ hotline để thông báo, cửa hàng xác nhận điều kiện, gửi hàng về để kiểm tra, đổi sản phẩm hoặc hoàn tiền.",
                process);
    }
}
