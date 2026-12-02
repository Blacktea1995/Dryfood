package com.evomap.dryfood.service;

import java.nio.charset.StandardCharsets;

/**
 * Dung chuoi QR chuyen khoan theo chuan VietQR (EMVCo Merchant-Presented QR).
 *
 * <p>Vi sao tu dung thay vi goi dich vu ngoai: chuoi QR chi la du lieu van ban
 * theo mot chuan cong khai, tu dung duoc bang JDK nen khong phu thuoc vao mang,
 * khong lo so tien va noi dung chuyen khoan cho ben thu ba, va khong chet khi
 * dich vu ben ngoai doi. Frontend chi can ve chuoi nay thanh anh.
 *
 * <p>Cau truc EMVCo: moi truong la {@code ID (2 so) + do dai (2 so) + gia tri}.
 * Thu tu bat buoc: 00 payload format, 01 point of initiation, 38 consumer account
 * information, 53 tien te, 54 so tien, 58 ma quoc gia, 62 du lieu bo sung, 63 CRC.
 *
 * <p>Gia tri {@code null} hoac rong bi bo qua toan bo truong do — EMVCo khong cho
 * phep truong do dai 0, va chuoi thieu truong tuy chon van hop le.
 */
public final class VietQrBuilder {

    /** Ma tien te VND theo ISO 4217. */
    static final String CURRENCY_VND = "704";

    /** Ma quoc gia Viet Nam theo ISO 3166-1 alpha-2. */
    static final String COUNTRY_VN = "VN";

    /** GUID cua dich vu tai khoan theo chuan VietQR (NAPAS). */
    static final String NAPAS_GUID = "A000000727";

    /** Chuyen tien den tai khoan. */
    static final String SERVICE_TO_ACCOUNT = "QRIBFTTA";

    /** Phuong phap khoi tao dong: co so tien nen moi lan quet la mot giao dich. */
    static final String POINT_DYNAMIC = "12";

    private VietQrBuilder() {
    }

    /**
     * Dung chuoi QR day du.
     *
     * @param bankBin     ma ngan hang theo VietQR (6 chu so), vi du "970436"
     * @param accountNo   so tai khoan nhan
     * @param amount      so tien VND, lam tron ve so nguyen; {@code <= 0} thi khong
     *                    ghi so tien (khach tu nhap)
     * @param content     noi dung chuyen khoan, vi du "THANHTOAN DH2026..."
     * @return chuoi QR da co CRC o cuoi
     */
    public static String build(String bankBin, String accountNo, long amount, String content) {
        if (isBlank(bankBin) || isBlank(accountNo)) {
            throw new IllegalArgumentException(
                    "Thieu cau hinh ngan hang (BANK_BIN / BANK_ACCOUNT_NO) nen khong dung duoc ma QR");
        }

        StringBuilder qr = new StringBuilder();
        qr.append(field("00", "01"));
        qr.append(field("01", POINT_DYNAMIC));

        // 38: thong tin tai khoan nhan, gom 3 truong con long nhau.
        String beneficiary = field("00", bankBin.trim())
                + field("01", accountNo.trim());
        String consumer = field("00", NAPAS_GUID)
                + field("01", beneficiary)
                + field("02", SERVICE_TO_ACCOUNT);
        qr.append(field("38", consumer));

        qr.append(field("53", CURRENCY_VND));
        if (amount > 0) {
            qr.append(field("54", Long.toString(amount)));
        }
        qr.append(field("58", COUNTRY_VN));

        // 62/08: noi dung chuyen khoan. Ngan hang hien nguyen van, nen day la cho
        // dat ma don de nhan vien doi soat sao ke.
        if (!isBlank(content)) {
            qr.append(field("62", field("08", content.trim())));
        }

        // 63: CRC tinh tren toan bo chuoi phia truoc, ke ca "6304".
        String withoutCrc = qr + "6304";
        return withoutCrc + crc16(withoutCrc);
    }

    /**
     * Mot truong EMVCo: ID 2 so + do dai 2 so (zero-pad) + gia tri.
     *
     * <p>Do dai tinh bang byte UTF-8, khong phai ky tu: noi dung tieng Viet co dau
     * chiem nhieu byte hon so ky tu, dem sai la chuoi QR hong.
     */
    private static String field(String id, String value) {
        int length = value.getBytes(StandardCharsets.UTF_8).length;
        if (length > 99) {
            throw new IllegalArgumentException(
                    "Truong " + id + " dai " + length + " byte, vuot gioi han 99 cua EMVCo");
        }
        return id + (length < 10 ? "0" + length : String.valueOf(length)) + value;
    }

    /**
     * CRC-16/CCITT-FALSE: da thuc 0x1021, gia tri dau 0xFFFF, khong dao bit cuoi.
     *
     * <p>Day la bien the EMVCo quy dinh, khong phai CRC-16/XMODEM (tuy cung da
     * thuc nhung gia tri dau 0x0000) — dung nham bien the thi ung dung ngan hang
     * bao "ma QR khong hop le".
     *
     * @return 4 ky tu hex viet HOA
     */
    public static String crc16(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x8000) != 0) {
                    crc = (crc << 1) ^ 0x1021;
                } else {
                    crc <<= 1;
                }
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
