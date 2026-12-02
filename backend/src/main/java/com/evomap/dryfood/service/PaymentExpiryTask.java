package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tac vu dinh ky huy don chuyen khoan qua han chua thanh toan.
 *
 * <p><b>Mac dinh TAT</b> ({@code payment.transfer.expire-minutes=0}). Chi khi chu
 * cua hang chu dong dat so phut moi co hieu luc: tu dong huy don cua khach la hanh
 * dong co hau qua that, khong duoc bat len ma khong co su dong y.
 *
 * <p>Huy qua {@link OrderCancellationService} chu khong tu lam, de kho va luot
 * voucher duoc hoan giong het luong khach tu huy.
 */
@Component
public class PaymentExpiryTask {

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryTask.class);

    private final OrderRepository orderRepository;
    private final OrderCancellationService cancellationService;
    private final BankTransferService bankTransferService;

    public PaymentExpiryTask(OrderRepository orderRepository,
                             OrderCancellationService cancellationService,
                             BankTransferService bankTransferService) {
        this.orderRepository = orderRepository;
        this.cancellationService = cancellationService;
        this.bankTransferService = bankTransferService;
    }

    /**
     * Chay moi 5 phut.
     *
     * <p>Khong chay khi chua bat cau hinh: thoat ngay o dau ham, truoc khi cham
     * vao co so du lieu.
     */
    @Scheduled(fixedDelayString = "${payment.transfer.sweep-ms:300000}", initialDelay = 60_000)
    @Transactional
    public void cancelExpiredTransfers() {
        if (!bankTransferService.isExpiryEnabled()) {
            return;
        }

        LocalDateTime before = LocalDateTime.now().minusMinutes(bankTransferService.expireMinutes());
        // So sanh voi enum qua tham so, khong viet ten hang so vao JPQL: JPQL khong
        // hieu ten lop long nhau kieu Order.PaymentStatus.PAID va se loi cu phap.
        List<Order> expired = orderRepository.findExpiredUnpaidTransfers(
                List.of(Order.PaymentMethod.TRANSFER),
                OrderCancellationService.cancellableStatuses(),
                Order.PaymentStatus.PAID,
                before);

        int cancelled = 0;
        for (Order order : expired) {
            // Don da khai "toi da chuyen khoan" van huy duoc: khai bao khong phai
            // bang chung tien da ve, va nhan vien co the doi soat sau.
            if (cancellationService.cancelExpiredTransfer(order) != null) {
                cancelled++;
            }
        }

        if (cancelled > 0) {
            // Khong ghi so tai khoan hay so tien: log chi de biet tac vu co chay.
            log.info("Tu dong huy {} don chuyen khoan qua han chua thanh toan", cancelled);
        }
    }
}
