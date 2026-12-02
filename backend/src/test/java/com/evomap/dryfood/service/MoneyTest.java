package com.evomap.dryfood.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Kiem tra cach tinh tien VND so nguyen.
 *
 * <p>Muc dich: bao dam moi phep tinh tien deu lam tron ve dong va khong bao gio
 * sinh so le, vi he thong luu tien trong cot Double.
 */
class MoneyTest {

    @Test
    @DisplayName("Lam tron ve dong theo kieu thuong (HALF_UP)")
    void roundsHalfUp() {
        assertEquals(10_000L, Money.toLong(9_999.5));
        assertEquals(9_999L, Money.toLong(9_999.4));
        assertEquals(0L, Money.toLong(0.4));
        assertEquals(1L, Money.toLong(0.5));
    }

    @Test
    @DisplayName("Gia tri null duoc coi la 0, khong nem loi")
    void nullBecomesZero() {
        assertEquals(0L, Money.toLong((Double) null));
        assertEquals(0L, Money.toLong((BigDecimal) null));
    }

    @Test
    @DisplayName("Ghi nguoc xuong Double luon la so nguyen")
    void writesIntegralDouble() {
        assertEquals(150_000.0, Money.toDouble(150_000L));
        assertEquals(150_000L, Money.toLong(Money.toDouble(150_000L)));
    }

    @Test
    @DisplayName("Phan tram: 10% cua 199.000 la 19.900")
    void percentOfAmount() {
        assertEquals(19_900L, Money.percent(199_000L, new BigDecimal("10")));
    }

    @Test
    @DisplayName("Phan tram le cung lam tron ve dong")
    void percentRoundsToDong() {
        // 12.5% cua 99.999 = 12.499,875 -> 12.500
        assertEquals(12_500L, Money.percent(99_999L, new BigDecimal("12.5")));
    }

    @Test
    @DisplayName("Phan tram voi so tien hoac ti le khong hop le tra 0")
    void percentGuards() {
        assertEquals(0L, Money.percent(0L, new BigDecimal("10")));
        assertEquals(0L, Money.percent(-5L, new BigDecimal("10")));
        assertEquals(0L, Money.percent(100_000L, null));
        assertEquals(0L, Money.percent(100_000L, new BigDecimal("0")));
        assertEquals(0L, Money.percent(100_000L, new BigDecimal("-3")));
    }

    @Test
    @DisplayName("Giam gia khong duoc am va khong vuot qua tong tien")
    void capsDiscount() {
        assertEquals(0L, Money.capDiscount(-1L, 100_000L));
        assertEquals(0L, Money.capDiscount(50_000L, 0L));
        assertEquals(30_000L, Money.capDiscount(30_000L, 100_000L));
        assertEquals(100_000L, Money.capDiscount(150_000L, 100_000L));
    }

    @Test
    @DisplayName("Cong tien khong bao gio am")
    void sumNeverNegative() {
        assertEquals(150L, Money.sum(100L, 50L));
        assertEquals(0L, Money.sum(100L, -300L));
    }

    @Test
    @DisplayName("Gioi han trong doan [min, max]")
    void clamps() {
        assertEquals(10L, Money.clamp(5L, 10L, 20L));
        assertEquals(20L, Money.clamp(99L, 10L, 20L));
        assertEquals(15L, Money.clamp(15L, 10L, 20L));
    }
}
