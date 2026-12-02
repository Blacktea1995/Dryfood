package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Thong tin chuyen khoan cua cua hang, lay tu cau hinh.
 *
 * <p>Khong dat so tai khoan trong ma nguon: so tai khoan that phai den tu bien moi
 * truong ({@code payment.bank.*}). Chua cau hinh thi {@link #isConfigured()} tra
 * false, va luc do giao dien <b>khong hien</b> lua chon chuyen khoan — thay vi
 * hien mot so tai khoan bia ra de khach chuyen tien that vao do.
 */
@Service
public class BankTransferService {

    /**
     * Tien to noi dung chuyen khoan, dat truoc ma don de doi soat sao ke.
     *
     * <p>Yeu cau nang cap (muc 6) chi dinh ro noi dung dang {@code THANHTOAN <ma don>},
     * vi du {@code THANHTOAN DH123456}. Doi tu "DRYFOOD" sang day la doi mot hang so
     * duy nhat: {@link VietQrBuilder} khong biet gi ve tien to, no chi nhan chuoi
     * noi dung tu noi goi.
     */
    public static final String CONTENT_PREFIX = "THANHTOAN";

    private final String bankBin;
    private final String accountNo;
    private final String accountName;
    private final String bankName;
    private final int expireMinutes;

    public BankTransferService(
            @Value("${payment.bank.bin:}") String bankBin,
            @Value("${payment.bank.account-no:}") String accountNo,
            @Value("${payment.bank.account-name:}") String accountName,
            @Value("${payment.bank.name:}") String bankName,
            @Value("${payment.transfer.expire-minutes:0}") int expireMinutes) {
        this.bankBin = trimToNull(bankBin);
        this.accountNo = trimToNull(accountNo);
        this.accountName = trimToNull(accountName);
        this.bankName = trimToNull(bankName);
        this.expireMinutes = Math.max(0, expireMinutes);
    }

    private static String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    /**
     * Du cau hinh toi thieu de dung duoc QR chua.
     *
     * <p>Chi doi hoi ma ngan hang va so tai khoan: do la hai truong bat buoc de
     * mot khoan chuyen di duoc. Ten chu tai khoan va ten ngan hang chi de hien thi,
     * thieu thi van hien thong tin dang chu.
     */
    public boolean isConfigured() {
        return bankBin != null && accountNo != null;
    }

    /** So phut don chuyen khoan duoc giu truoc khi bi huy vi qua han. 0 = tat. */
    public int expireMinutes() {
        return expireMinutes;
    }

    public boolean isExpiryEnabled() {
        return expireMinutes > 0;
    }

    /** Noi dung chuyen khoan cho mot don: tien to + ma don. */
    public String transferContent(Order order) {
        return CONTENT_PREFIX + " " + order.getOrderCode();
    }

    /**
     * Dung chuoi QR cho don.
     *
     * <p>So tien lay tu don da luu o server, khong bao gio lay tu client.
     */
    public String qrPayload(Order order) {
        return VietQrBuilder.build(bankBin, accountNo, Money.toLong(order.getTotalAmount()),
                transferContent(order));
    }

    /**
     * Thong tin de giao dien hien dang chu ben canh ma QR.
     *
     * <p>Luon tra ve ca ban chu: khach khong quet duoc ma (dien thoai hong camera,
     * dang dung may tinh) van phai chuyen duoc tay.
     */
    public PaymentInfo paymentInfo(Order order) {
        return new PaymentInfo(
                isConfigured(),
                bankBin,
                bankName,
                accountNo,
                accountName,
                Money.toLong(order.getTotalAmount()),
                transferContent(order),
                expireMinutes,
                isConfigured() ? qrPayload(order) : null);
    }

    /**
     * Thong tin chuyen khoan gui cho client.
     *
     * @param configured     du cau hinh de chuyen khoan duoc chua
     * @param bankBin        ma ngan hang VietQR
     * @param bankName       ten ngan hang de hien thi (null = chua dat)
     * @param accountNo      so tai khoan
     * @param accountName    ten chu tai khoan (null = chua dat)
     * @param amount         so tien phai chuyen, don vi VND
     * @param content        noi dung chuyen khoan
     * @param expireMinutes  so phut het han, 0 = khong gioi han
     * @param qrPayload      chuoi QR EMVCo, null neu chua cau hinh
     */
    public record PaymentInfo(
            boolean configured,
            String bankBin,
            String bankName,
            String accountNo,
            String accountName,
            long amount,
            String content,
            int expireMinutes,
            String qrPayload) {
    }
}
