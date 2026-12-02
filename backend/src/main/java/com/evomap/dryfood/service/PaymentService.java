package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.exception.ForbiddenException;
import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.PaymentMethod;
import com.evomap.dryfood.model.Order.PaymentStatus;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.repository.OrderStatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Nghiep vu thanh toan chuyen khoan (chuc nang 4).
 *
 * <p>Diem mau chot cua thiet ke: <b>he thong khong tu biet tien da ve hay chua</b>
 * vi chua co webhook ngan hang. Vi vay quyen doi trang thai duoc tach lam hai:
 *
 * <ul>
 *   <li>Khach chi duoc <b>khai bao</b> da chuyen ({@code UNPAID} →
 *       {@code AWAITING_VERIFICATION}). Khai bao khong lam don thanh da thanh toan.</li>
 *   <li>Chi nhan vien/quan tri moi duoc xac nhan <b>da nhan tien</b>
 *       ({@code AWAITING_VERIFICATION} → {@code PAID}) sau khi doi soat sao ke,
 *       hoac tra ve {@code UNPAID} khi khong thay khoan tien.</li>
 * </ul>
 *
 * <p>Moi thay doi deu ghi mot dong {@link OrderStatusHistory} kem nguoi thuc hien,
 * nen trang quan ly don doc duoc ai lam gi, luc nao.
 */
@Service
public class PaymentService {

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;

    public PaymentService(OrderRepository orderRepository,
                          OrderStatusHistoryRepository historyRepository) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
    }

    /** Don co phai don chuyen khoan khong (ca hai ma cu va moi). */
    private static boolean isBankTransfer(Order order) {
        PaymentMethod method = order.getPaymentMethod();
        return method == PaymentMethod.TRANSFER;
    }

    /**
     * Khach bam "Toi da chuyen khoan".
     *
     * <p>Goi lap lai khong gay loi: don da o {@code AWAITING_VERIFICATION} thi tra
     * ve nguyen trang thai, khong ghi them lich su trung lap. Day la yeu cau nghiep
     * vu vi khach co the bam hai lan do mang chap chon.
     *
     * @param orderId    don can khai bao
     * @param customerId khach dang dang nhap (lay tu token, khong phai tu body)
     */
    @Transactional
    public Order claimTransferred(Long orderId, Long customerId) {
        Order order = loadOwnedOrder(orderId, customerId);

        if (!isBankTransfer(order)) {
            throw new BadRequestException(
                    "Đơn hàng này không thanh toán bằng chuyển khoản nên không có bước xác nhận chuyển khoản.");
        }
        if (order.getStatus() == Order.Status.CANCELLED) {
            throw new ConflictException(
                    "Đơn hàng đã hủy (" + order.getOrderCode() + ") nên không thể khai báo chuyển khoản.");
        }
        if (order.effectivePaymentStatus() == PaymentStatus.PAID) {
            throw new ConflictException(
                    "Đơn hàng đã được xác nhận thanh toán, không cần khai báo thêm.");
        }

        // Da khai bao roi: tra ve nguyen trang, khong ghi lich su trung.
        if (order.effectivePaymentStatus() == PaymentStatus.AWAITING_VERIFICATION) {
            return order;
        }

        // TUYET DOI khong doi sang PAID: chi nhan vien doi soat moi xac nhan duoc.
        order.setPaymentStatus(PaymentStatus.AWAITING_VERIFICATION);
        order.setPaymentClaimedAt(LocalDateTime.now());
        Order saved = orderRepository.save(order);

        addHistory(saved, "Khách xác nhận đã chuyển khoản, chờ đối soát",
                OrderStatusHistory.Actor.CUSTOMER, null);
        return saved;
    }

    /**
     * Nhan vien xac nhan da nhan duoc tien.
     *
     * <p>Chi tu {@code AWAITING_VERIFICATION} (hoac {@code UNPAID} — truong hop
     * khach chuyen nhung khong bam nut). Khong cho xac nhan tren don da huy: tien
     * cua don huy phai di theo luong hoan, khong phai luong xac nhan da thu.
     */
    @Transactional
    public Order confirmPaid(Long orderId, String staffName, String note) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id=" + orderId));

        if (order.getStatus() == Order.Status.CANCELLED) {
            throw new ConflictException(
                    "Đơn hàng đã hủy (" + order.getOrderCode() + ") nên không thể xác nhận đã nhận tiền. "
                            + "Hãy xử lý theo luồng hoàn tiền.");
        }
        if (order.effectivePaymentStatus() == PaymentStatus.PAID) {
            return order;
        }

        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaidAt(LocalDateTime.now());
        order.setPaidBy(staffName);
        order.setPaymentNote(trimToNull(note));
        Order saved = orderRepository.save(order);

        addHistory(saved, "Nhân viên xác nhận đã nhận được tiền"
                        + (trimToNull(note) != null ? ": " + trimToNull(note) : ""),
                OrderStatusHistory.Actor.STAFF, staffName);
        return saved;
    }

    /**
     * Nhan vien khong thay khoan tien nao: tra don ve {@code UNPAID}.
     *
     * <p>Bat buoc co ly do de khach biet vi sao don quay lai trang thai chua thanh
     * toan, thay vi tuong da chuyen xong.
     */
    @Transactional
    public Order rejectClaim(Long orderId, String staffName, String reason) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id=" + orderId));

        if (order.effectivePaymentStatus() == PaymentStatus.PAID) {
            throw new ConflictException(
                    "Đơn hàng đã được xác nhận thanh toán. Nếu cần hoàn tiền, hãy dùng luồng hoàn tiền.");
        }
        if (order.getStatus() == Order.Status.CANCELLED) {
            throw new ConflictException("Đơn hàng đã hủy (" + order.getOrderCode() + ").");
        }

        String reasonText = trimToNull(reason);
        if (reasonText == null) {
            throw new BadRequestException("Vui lòng ghi lý do chưa nhận được tiền.");
        }
        if (reasonText.length() > 200) {
            throw new BadRequestException("Lý do tối đa 200 ký tự.");
        }

        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setPaymentClaimedAt(null);
        order.setPaymentNote(reasonText);
        Order saved = orderRepository.save(order);

        addHistory(saved, "Nhân viên chưa nhận được tiền: " + reasonText,
                OrderStatusHistory.Actor.STAFF, staffName);
        return saved;
    }

    /**
     * Thong tin QR de khach mo lai man hinh thanh toan.
     *
     * <p>Chi chu don moi lay duoc: so tai khoan nhan + so tien + noi dung la du
     * lieu nhay cam, khong duoc tra cho nguoi khac.
     */
    @Transactional(readOnly = true)
    public Order loadOwnedOrder(Long orderId, Long customerId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id=" + orderId));
        if (customerId == null || order.getCustomer() == null
                || !customerId.equals(order.getCustomer().getId())) {
            // Tra 403 chu khong phai 404: da dang nhap nhung khong phai chu don.
            throw new ForbiddenException("Bạn không phải chủ đơn hàng này.");
        }
        return order;
    }

    private void addHistory(Order order, String note, OrderStatusHistory.Actor actor, String actorName) {
        historyRepository.save(new OrderStatusHistory(order, order.getStatus(), note, actor, actorName));
    }

    private static String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
