package com.evomap.dryfood.controller;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.exception.ForbiddenException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.User;
import com.evomap.dryfood.service.BankTransferService;
import com.evomap.dryfood.service.PaymentService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * Thanh toan chuyen khoan bang ma QR (chuc nang 4).
 *
 * <p>Phan quyen la phan quan trong nhat cua lop nay:
 *
 * <ul>
 *   <li>Lay thong tin QR va khai bao da chuyen: <b>chi chu don</b>. So tai khoan
 *       nhan, so tien, noi dung chuyen khoan la du lieu rieng cua don.</li>
 *   <li>Xac nhan da nhan tien / chua nhan duoc: <b>chi nhan vien</b>. Khach khong
 *       bao gio tu danh dau duoc don la da thanh toan.</li>
 * </ul>
 *
 * <p>Chan quyen duoc lam o hai lop: {@code AuthInterceptor} chan theo duong dan
 * (POST vao /api/orders/** mac dinh cho khach, nen phai liet ke rieng), va lop nay
 * kiem tra lai vai tro. Mot lop bi sua sai thi lop con lai van giu.
 */
@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class PaymentController {

    private final PaymentService paymentService;
    private final BankTransferService bankTransferService;

    public PaymentController(PaymentService paymentService,
                             BankTransferService bankTransferService) {
        this.paymentService = paymentService;
        this.bankTransferService = bankTransferService;
    }

    /**
     * Thong tin chuyen khoan cua don (ma QR + thong tin dang chu).
     *
     * <p>Khach mo lai man hinh QR tu chi tiet don khi don con chua thanh toan.
     */
    @GetMapping("/{id}/payment")
    public PaymentResponse payment(@PathVariable Long id, @RequestAttribute("user") User user) {
        requireCustomer(user);
        Order order = paymentService.loadOwnedOrder(id, user.getCustomerId());

        if (!isBankTransfer(order)) {
            throw new BadRequestException("Don hang nay khong thanh toan bang chuyen khoan.");
        }

        return buildResponse(order);
    }

    /**
     * Khach khai da chuyen khoan.
     *
     * <p>Chi doi sang {@code AWAITING_VERIFICATION}, khong bao gio {@code PAID}.
     * Goi lap lai khong loi.
     */
    @PostMapping("/{id}/payment-claim")
    public PaymentResponse claim(@PathVariable Long id, @RequestAttribute("user") User user) {
        requireCustomer(user);
        Order order = paymentService.claimTransferred(id, user.getCustomerId());
        return buildResponse(order);
    }

    /** Nhan vien xac nhan da nhan duoc tien. */
    @PostMapping("/{id}/payment-confirm")
    public PaymentResponse confirm(@PathVariable Long id,
                                   @RequestBody(required = false) PaymentDecision body,
                                   @RequestAttribute("user") User user) {
        requireStaff(user);
        Order order = paymentService.confirmPaid(id, user.getName(), body == null ? null : body.note());
        return buildResponse(order);
    }

    /** Nhan vien khong thay khoan tien: tra don ve chua thanh toan kem ly do. */
    @PostMapping("/{id}/payment-reject")
    public PaymentResponse reject(@PathVariable Long id,
                                  @RequestBody(required = false) PaymentDecision body,
                                  @RequestAttribute("user") User user) {
        requireStaff(user);
        Order order = paymentService.rejectClaim(id, user.getName(), body == null ? null : body.reason());
        return buildResponse(order);
    }

    /**
     * Dung phan hoi cho ca 4 endpoint.
     *
     * <p>Tra kem trang thai thanh toan va so phut con lai de giao dien hien dong ho
     * dem nguoc ma khong phai tu tinh tu {@code createdAt}.
     */
    private PaymentResponse buildResponse(Order order) {
        BankTransferService.PaymentInfo info = bankTransferService.paymentInfo(order);

        LocalDateTime expiresAt = null;
        long secondsLeft = 0;
        if (bankTransferService.isExpiryEnabled() && order.getStatus() != Order.Status.CANCELLED) {
            expiresAt = order.getCreatedAt().plusMinutes(bankTransferService.expireMinutes());
            secondsLeft = Math.max(0,
                    java.time.Duration.between(LocalDateTime.now(), expiresAt).getSeconds());
        }

        return new PaymentResponse(
                order.getId(),
                order.getOrderCode(),
                order.getStatus().name(),
                order.effectivePaymentStatus().name(),
                order.getPaymentClaimedAt(),
                order.getPaidAt(),
                order.getPaidBy(),
                order.getPaymentNote(),
                order.getCreatedAt(),
                expiresAt,
                secondsLeft,
                info.amount(),
                info.content(),
                info.bankBin(),
                info.bankName(),
                info.accountNo(),
                info.accountName(),
                info.configured(),
                info.qrPayload());
    }

    private static boolean isBankTransfer(Order order) {
        return order.getPaymentMethod() == Order.PaymentMethod.TRANSFER;
    }

    private static void requireCustomer(User user) {
        if (user.getCustomerId() == null) {
            throw new ForbiddenException(
                    "Tài khoản này không gắn với khách hàng nào nên không có đơn để thanh toán.");
        }
    }

    private static void requireStaff(User user) {
        if (user.getRole() != User.Role.ADMIN) {
            throw new ForbiddenException("Chỉ nhân viên/quản trị mới được xác nhận thanh toán.");
        }
    }

    /** Quyet dinh cua nhan vien. Moi endpoint doc mot truong khac nhau. */
    public record PaymentDecision(String note, String reason) {
    }

    /** Thong tin thanh toan gui cho giao dien. */
    public record PaymentResponse(
            Long orderId,
            String orderCode,
            String orderStatus,
            String paymentStatus,
            LocalDateTime paymentClaimedAt,
            LocalDateTime paidAt,
            String paidBy,
            String paymentNote,
            LocalDateTime createdAt,
            LocalDateTime expiresAt,
            long secondsLeft,
            long amount,
            String content,
            String bankBin,
            String bankName,
            String accountNo,
            String accountName,
            boolean configured,
            String qrPayload) {
    }
}
