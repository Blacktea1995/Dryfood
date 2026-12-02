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

    /**
     * Địa chỉ kho là chữ Việt có dấu và được ghi thẳng vào đơn hàng, rồi hiện ra
     * cho cả khách lẫn nhân viên. Viết sai mã hoá ở đây thì địa chỉ kho trong mọi
     * đơn mới đều thành "Nguyá»…n VÄƒn Báº£o" — đúng loại lỗi đã xảy ra một lần khi
     * địa chỉ được dán thẳng vào file.
     */
    @Test
    @DisplayName("Dia chi kho va ten cua hang trong application.properties khong bi loi bang ma")
    void deliveryAddressIsReadable() throws Exception {
        PropertiesPropertySourceLoader loader = new PropertiesPropertySourceLoader();
        List<PropertySource<?>> sources = loader.load("application",
                new ClassPathResource("application.properties"));

        String warehouse = null;
        String shopName = null;
        for (PropertySource<?> source : sources) {
            Object w = source.getProperty("delivery.warehouse.address");
            Object n = source.getProperty("shop.location.name");
            if (w != null) {
                warehouse = w.toString();
            }
            if (n != null) {
                shopName = n.toString();
            }
        }

        assertNotNull(warehouse, "Phai doc duoc delivery.warehouse.address");
        // Gia tri mac dinh nam sau dau ':' cua placeholder ${ENV:default}.
        String value = warehouse.contains(":") ? warehouse.substring(warehouse.indexOf(':') + 1) : warehouse;
        if (value.endsWith("}")) {
            value = value.substring(0, value.length() - 1);
        }
        assertEquals("12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, Thành phố Hồ Chí Minh, Việt Nam",
                value.trim(),
                "Dia chi kho bi loi bang ma - dia chi trong don hang se sai");

        assertNotNull(shopName);
        String shopValue = shopName.contains(":") ? shopName.substring(shopName.indexOf(':') + 1) : shopName;
        if (shopValue.endsWith("}")) {
            shopValue = shopValue.substring(0, shopValue.length() - 1);
        }
        assertEquals("Cửa hàng Dryfood", shopValue.trim());
    }
}
