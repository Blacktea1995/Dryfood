package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.PaymentStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiem tra thong tin chuyen khoan va ma QR (muc 6 cua yeu cau nang cap).
 *
 * <p>Test chay tren gia tri cau hinh cua profile test (so tai khoan gia), vi hai ly do:
 * <ol>
 *   <li>Khong khoa so tai khoan that vao ma nguon: doi ngan hang la doi cau hinh,
 *       khong phai sua test.</li>
 *   <li>Kiem tra duoc <b>quy tac</b> dang sau: noi dung dung tien to {@code THANHTOAN},
 *       so tien lay tu don chu khong phai tu client, va ma QR chi chua so tien do.</li>
 * </ol>
 */
class BankTransferServiceTest {

    private static BankTransferService service(String accountNo) {
        return new BankTransferService("970436", accountNo, "NGUYEN VAN TEST", "Vietcombank (test)", 0);
    }

    private static Order order(String code, long total) {
        Customer c = new Customer("Khach QR", "qr@example.com", "0901234567", "1 Le Loi, Quan 1");
        Order o = new Order(c);
        o.setOrderCode(code);
        o.setTotalAmount((double) total);
        return o;
    }

    @Test
    @DisplayName("Nội dung chuyển khoản đúng dạng THANHTOAN <mã đơn>")
    void transferContentFollowsSpec() {
        BankTransferService svc = service("0000000001");

        assertEquals("THANHTOAN DH123456", svc.transferContent(order("DH123456", 250_000)));
    }

    @Test
    @DisplayName("Số tiền trên mã QR lấy từ đơn đã lưu, không lấy từ client")
    void amountComesFromStoredOrder() {
        BankTransferService svc = service("0000000001");
        Order o = order("DH777", 1_290_000);

        BankTransferService.PaymentInfo info = svc.paymentInfo(o);

        assertEquals(1_290_000L, info.amount());
        assertNotNull(info.qrPayload());
        // 1290000 VND = "1290000" trong truong 54 cua EMVCo.
        assertTrue(info.qrPayload().contains("54071290000"),
                "ma QR phai mang dung so tien cua don: " + info.qrPayload());
    }

    @Test
    @DisplayName("Mã QR mang đúng số tài khoản đang cấu hình")
    void qrPayloadCarriesConfiguredAccount() {
        BankTransferService svc = service("0000000001");

        BankTransferService.PaymentInfo info = svc.paymentInfo(order("DH778", 100_000));

        assertTrue(info.qrPayload().contains("0000000001"),
                "so tai khoan phai nam trong ma QR: " + info.qrPayload());
        assertTrue(info.qrPayload().startsWith("000201"), "phai la chuoi EMVCo hop le");
        assertTrue(info.qrPayload().contains("970436"), "phai mang BIN ngan hang");
    }

    @Test
    @DisplayName("Chưa cấu hình số tài khoản thì không được hiện số bịa")
    void unconfiguredHidesAccountButKeepsShape() {
        BankTransferService svc = new BankTransferService("970436", "", "", "", 0);
        Order o = order("DH779", 100_000);

        BankTransferService.PaymentInfo info = svc.paymentInfo(o);

        assertFalse(info.configured());
        assertNull(info.qrPayload(), "chua cau hinh thi khong duoc tra ve ma QR nao");
    }

    @Test
    @DisplayName("Không có đường nào tự đánh dấu đơn đã trả tiền")
    void buildingQrNeverMarksPaid() {
        BankTransferService svc = service("0000000001");
        Order o = order("DH780", 100_000);
        assertEquals(PaymentStatus.UNPAID, o.effectivePaymentStatus(), "don moi phai la Chua thanh toan");

        svc.paymentInfo(o);
        svc.qrPayload(o);

        assertEquals(PaymentStatus.UNPAID, o.effectivePaymentStatus(),
                "tao ma QR khong duoc dong vao trang thai thanh toan cua don");
        assertNull(o.getPaymentStatus(),
                "khong duoc ghi bat ky gia tri thanh toan nao xuong don khi chi tao ma QR");
    }
}
