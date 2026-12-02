package com.evomap.dryfood.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra chuoi QR VietQR (EMVCo).
 *
 * <p>Khong the "nhin bang mat" mot chuoi QR de biet dung hay sai, nen test phai
 * kiem tra ba thu bang may: (1) cac truong bat buoc co mat dung thu tu, (2) so
 * tien va noi dung nam dung trong chuoi, (3) CRC tinh lai tu chinh chuoi phai
 * trung voi 4 ky tu cuoi. Sai CRC la loi hay gap nhat va hau qua la ung dung ngan
 * hang tu choi ma QR.
 */
class VietQrBuilderTest {

    private static final String BIN = "970436";
    private static final String ACC = "0123456789";

    /**
     * Doc gia tri cua mot truong EMVCo theo ID (chi cap ngoai cung).
     *
     * <p>Phai doc theo BYTE UTF-8 chu khong theo ky tu: do dai khai bao trong chuoi
     * QR la so byte, nen noi dung co dau tieng Viet ma doc theo ky tu se lech vi tri
     * va tra ve gia tri sai.
     */
    private static String readField(String payload, String id) {
        byte[] bytes = payload.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int i = 0;
        while (i + 4 <= bytes.length) {
            String fid = new String(bytes, i, 2, java.nio.charset.StandardCharsets.UTF_8);
            int len = Integer.parseInt(new String(bytes, i + 2, 2,
                    java.nio.charset.StandardCharsets.UTF_8));
            String value = new String(bytes, i + 4, len, java.nio.charset.StandardCharsets.UTF_8);
            if (fid.equals(id)) {
                return value;
            }
            i += 4 + len;
        }
        return null;
    }

    @Test
    @DisplayName("Chuoi QR co day du truong bat buoc theo thu tu EMVCo")
    void hasRequiredFieldsInOrder() {
        String qr = VietQrBuilder.build(BIN, ACC, 250_000, "DRYFOOD DH20260101120000123");

        assertTrue(qr.startsWith("000201"), "phai bat dau bang payload format 000201");
        assertEquals("12", readField(qr, "01"), "co so tien nen phai la 12 (dynamic)");
        assertEquals("704", readField(qr, "53"), "tien te phai la VND");
        assertEquals("250000", readField(qr, "54"), "so tien phai khop");
        assertEquals("VN", readField(qr, "58"));
        assertTrue(qr.contains("6304"), "phai co truong CRC");
    }

    @Test
    @DisplayName("CRC tinh lai tu chuoi phai trung 4 ky tu cuoi")
    void crcIsValid() {
        String qr = VietQrBuilder.build(BIN, ACC, 250_000, "DRYFOOD DH1");
        String body = qr.substring(0, qr.length() - 4);
        String crc = qr.substring(qr.length() - 4);

        assertEquals(4, crc.length());
        assertTrue(crc.matches("[0-9A-F]{4}"), "CRC phai la 4 ky tu hex viet HOA");
        assertEquals(VietQrBuilder.crc16(body), crc,
                "CRC phai tinh tren toan bo chuoi phia truoc, ke ca '6304'");
    }

    @Test
    @DisplayName("CRC dung bien the CCITT-FALSE (init 0xFFFF), khong phai XMODEM")
    void crcUsesCcittFalse() {
        // Gia tri chuan cua CRC-16/CCITT-FALSE voi chuoi "123456789" la 0x29B1.
        // Neu ai doi sang XMODEM (init 0x0000) thi test nay bao sai ngay.
        assertEquals("29B1", VietQrBuilder.crc16("123456789"));
    }

    @Test
    @DisplayName("So tai khoan va ma ngan hang nam trong truong 38")
    void beneficiaryIsNested() {
        String qr = VietQrBuilder.build(BIN, ACC, 100_000, "DRYFOOD DH2");
        String consumer = readField(qr, "38");

        assertTrue(consumer != null && consumer.contains("A000000727"), "phai co GUID NAPAS");
        assertTrue(consumer.contains(ACC), "so tai khoan phai nam trong truong 38");
        assertTrue(consumer.contains(BIN), "ma ngan hang phai nam trong truong 38");
        assertTrue(consumer.contains("QRIBFTTA"), "phai la chuyen tien den tai khoan");
    }

    @Test
    @DisplayName("Noi dung chuyen khoan chua ma don de doi soat sao ke")
    void contentCarriesOrderCode() {
        String qr = VietQrBuilder.build(BIN, ACC, 100_000, "DRYFOOD DH20260101120000123");
        String additional = readField(qr, "62");
        String content = readField(additional, "08");

        assertEquals("DRYFOOD DH20260101120000123", content);
    }

    @Test
    @DisplayName("Khong co so tien thi bo truong 54 thay vi ghi 0")
    void zeroAmountOmitsFieldFiftyFour() {
        // EMVCo khong cho truong do dai 0; ghi "540" + "100" la chuoi hong.
        String qr = VietQrBuilder.build(BIN, ACC, 0, "DRYFOOD DH3");
        assertEquals(null, readField(qr, "54"));
        // Chuoi van hop le va CRC van dung.
        String body = qr.substring(0, qr.length() - 4);
        assertEquals(VietQrBuilder.crc16(body), qr.substring(qr.length() - 4));
    }

    @Test
    @DisplayName("Do dai truong dem theo byte UTF-8, khong theo so ky tu")
    void lengthCountsUtf8Bytes() {
        // 4 ky tu tieng Viet co dau = 12 byte. Dem theo ky tu se ra 4 va chuoi hong.
        String content = "Đơn hàng";
        String qr = VietQrBuilder.build(BIN, ACC, 1000, content);
        int byteLen = content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;

        String additional = readField(qr, "62");
        String expectedInnerLength = String.format("08%02d", byteLen);
        assertTrue(additional.startsWith(expectedInnerLength),
                "do dai phai la " + byteLen + " byte, nhan duoc: " + additional);
        assertEquals(content, readField(additional, "08"));
        // Va CRC van phai dung sau khi ghep noi dung nhieu byte.
        String body = qr.substring(0, qr.length() - 4);
        assertEquals(VietQrBuilder.crc16(body), qr.substring(qr.length() - 4));
    }

    @Test
    @DisplayName("Thieu cau hinh ngan hang thi bao loi ro rang, khong dung chuoi QR hong")
    void missingConfigIsRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> VietQrBuilder.build("", ACC, 1000, "DRYFOOD DH4"));
        assertTrue(ex.getMessage().contains("BANK_BIN"));

        assertThrows(IllegalArgumentException.class,
                () -> VietQrBuilder.build(BIN, "  ", 1000, "DRYFOOD DH4"));
    }

    @Test
    @DisplayName("Khoang trang quanh cau hinh khong lam hong chuoi QR")
    void configIsTrimmed() {
        String a = VietQrBuilder.build(BIN, ACC, 1000, "DRYFOOD DH5");
        String b = VietQrBuilder.build(" " + BIN + " ", ACC + " ", 1000, " DRYFOOD DH5 ");
        assertEquals(a, b);
    }

    @Test
    @DisplayName("Chuoi QR khong chua ky tu xuong dong hay khoang trang o dau")
    void noWhitespaceLeak() {
        String qr = VietQrBuilder.build(BIN, ACC, 1000, "DRYFOOD DH6");
        assertFalse(qr.startsWith(" "));
        assertFalse(qr.contains("\n"));
    }
}
