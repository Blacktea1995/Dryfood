package com.evomap.dryfood.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Tinh tien VND bang so nguyen.
 *
 * <p>Rang buoc cua du an: tien te VND, so nguyen, khong dung so thuc. Nhung
 * schema hien tai luu gia tri tien trong cot {@code Double} (Order.totalAmount,
 * Product.price, Voucher.value...). Doi kieu cot se pha vo du lieu va toan bo API
 * dang chay, nen cach lam duoc chon la:
 *
 * <ul>
 *   <li>Moi phep tinh tien moi deu di qua lop nay, tinh bang {@code long} va
 *       {@code BigDecimal} voi scale 0.</li>
 *   <li>Gia tri ghi xuong cot {@code Double} luon la so nguyen da lam tron, nen
 *       khong mat chinh xac voi VND.</li>
 * </ul>
 *
 * <p>Lam tron: HALF_UP (lam tron thuong, giong cach khach hang van nghi).
 */
public final class Money {

    private Money() {
    }

    /** Doi mot gia tri tien bat ky ve so nguyen VND. Null duoc coi la 0. */
    public static long toLong(BigDecimal value) {
        if (value == null) {
            return 0L;
        }
        return value.setScale(0, RoundingMode.HALF_UP).longValue();
    }

    /** Doi gia tri tien dang luu trong cot Double ve so nguyen VND. */
    public static long toLong(Double value) {
        if (value == null || value.isNaN() || value.isInfinite()) {
            return 0L;
        }
        return toLong(BigDecimal.valueOf(value));
    }

    /** Ghi nguoc so nguyen VND xuong cot Double (luon la so nguyen). */
    public static double toDouble(long amount) {
        return (double) amount;
    }

    /** Cong hai gia tri tien, khong bao gio am. */
    public static long sum(long a, long b) {
        return Math.max(0L, a + b);
    }

    /**
     * Tinh phan tram cua mot so tien.
     *
     * @param amount so tien goc (VND)
     * @param percent phan tram, vi du 12.5
     */
    public static long percent(long amount, BigDecimal percent) {
        if (amount <= 0 || percent == null || percent.signum() <= 0) {
            return 0L;
        }
        return toLong(BigDecimal.valueOf(amount)
                .multiply(percent)
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP));
    }

    /** Gioi han gia tri trong doan [min, max]. */
    public static long clamp(long value, long min, long max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    /** So tien giam khong duoc am va khong vuot qua tong tien. */
    public static long capDiscount(long discount, long orderTotal) {
        if (discount <= 0 || orderTotal <= 0) {
            return 0L;
        }
        return Math.min(discount, orderTotal);
    }
}
