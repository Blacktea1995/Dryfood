package com.evomap.dryfood.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Chot lai quy tac ha cap dia chi cua {@link GeocodingService}.
 *
 * <p>Ly do co test nay: Nominatim khong phan giai duoc dia chi Viet Nam day du
 * ("12 Nguyen Van Bao, Phuong 4, Go Vap, Thanh pho Ho Chi Minh, Viet Nam" tra ve
 * rong) nhung lai dung khi bo cap phuong/quan. Do la han che du lieu that cua dich
 * vu, da kiem chung bang tay, va neu ai sua ham nay ma khong biet thi tinh nang
 * khoang cach lang le quay ve FALLBACK ma khong ai hieu vi sao.
 *
 * <p>Test nay khong goi mang: chi kiem tra danh sach bien the duoc tao ra.
 */
class GeocodingVariantsTest {

    @Test
    @DisplayName("Dia chi day du sinh ra bien the bo cap phuong/quan, giu so nha va ten duong")
    void fullAddressYieldsSimplifiedVariants() {
        List<String> variants = GeocodingService.addressVariants(
                "12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, Thành phố Hồ Chí Minh, Việt Nam");

        assertEquals("12 Nguyễn Văn Bảo, Phường 4, Gò Vấp, Thành phố Hồ Chí Minh, Việt Nam",
                variants.get(0), "Bien the dau tien phai la dia chi goc");
        assertTrue(variants.size() >= 2, "Phai co it nhat mot bien the rut gon");
        assertTrue(variants.contains("12 Nguyễn Văn Bảo, Thành phố Hồ Chí Minh, Việt Nam"),
                "Phai giu so nha + ten duong + tinh, bo phuong/quan; bien the nhan duoc: " + variants);
        assertTrue(variants.contains("12 Nguyễn Văn Bảo, Việt Nam"), "Phai co bien the ngan nhat");
    }

    @Test
    @DisplayName("Bien the khong trung lap va khong vuot qua gioi han so lan thu")
    void variantsAreDistinctAndBounded() {
        List<String> variants = GeocodingService.addressVariants(
                "250 Phan Xich Long, Phuong My An, Hai Chau, Da Nang");

        assertEquals(variants.size(), variants.stream().distinct().count(), "Khong duoc lap bien the");
        assertTrue(variants.size() <= 3, "Mot dia chi khong duoc thu qua 3 lan, dang co " + variants.size());
    }

    @Test
    @DisplayName("Dia chi ngan hoac rong khong sinh bien the rac")
    void shortAddressesAreHandled() {
        assertEquals(List.of("123 Lê Lợi"), GeocodingService.addressVariants("123 Lê Lợi"));
        assertTrue(GeocodingService.addressVariants("   ").isEmpty());
        assertTrue(GeocodingService.addressVariants(null).isEmpty());
    }

    @Test
    @DisplayName("Dau phay thua va khoang trang thua duoc chuan hoa")
    void whitespaceAndCommasAreNormalised() {
        List<String> variants = GeocodingService.addressVariants("  12 Nguyễn Văn Bảo ,, Phường 4 ,  Gò Vấp  ");
        assertEquals("12 Nguyễn Văn Bảo, Phường 4, Gò Vấp", variants.get(0));
    }
}
