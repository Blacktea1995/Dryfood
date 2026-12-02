package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Xac dinh hang cua mot tai khoan: khach moi, khach cu, hay VIP.
 *
 * <p>Chi tinh cac don <b>da hoan tat</b> ({@link com.evomap.dryfood.model.Order.Status#DELIVERED}).
 * Don dang giao va don da huy khong duoc tinh, dung theo yeu cau nghiep vu.
 *
 * <p>Nguong VIP lay tu cau hinh, khong hardcode: {@code tier.vip.min-total-spent},
 * {@code tier.vip.min-orders}, {@code tier.vip.window-days}. Dat ca ba bang 0 hoac
 * am thi tat han viec xet VIP - khong ai thanh VIP ngoai y muon cua chu cua hang.
 *
 * <p>Tinh lai moi lan hoi chu khong luu san vao bang khach hang: chi phi mot truy
 * van tong hop, doi lai khong bao gio lech khi don hang thay doi trang thai.
 */
@Service
public class VoucherTierService {

    /** Hang cua tai khoan. Gia tri cang lon cang cao. */
    public enum Tier {
        NEW,        // chua co don hoan tat nao
        RETURNING,  // tu 1 don hoan tat tro len
        VIP         // dat nguong chi tieu hoac so don trong khoang thoi gian cau hinh
    }

    private final OrderRepository orderRepository;

    private final double vipMinTotalSpent;
    private final int vipMinOrders;
    private final int vipWindowDays;

    public VoucherTierService(OrderRepository orderRepository,
                              @Value("${tier.vip.min-total-spent:2000000}") double vipMinTotalSpent,
                              @Value("${tier.vip.min-orders:5}") int vipMinOrders,
                              @Value("${tier.vip.window-days:365}") int vipWindowDays) {
        this.orderRepository = orderRepository;
        this.vipMinTotalSpent = vipMinTotalSpent;
        this.vipMinOrders = vipMinOrders;
        this.vipWindowDays = vipWindowDays;
    }

    /**
     * Hang cua khach. Chua dang nhap (customerId null) thi tra null - khong co hang.
     */
    public Tier tierOf(Long customerId) {
        if (customerId == null) {
            return null;
        }

        long completed = orderRepository.countCompletedByCustomer(customerId);
        if (completed == 0) {
            return Tier.NEW;
        }

        if (isVip(customerId)) {
            return Tier.VIP;
        }
        return Tier.RETURNING;
    }

    /**
     * Co dat nguong VIP khong.
     *
     * <p>Dat mot trong hai nguong la du: tong chi tieu, hoac so don, trong khoang
     * {@code window-days} ngay gan nhat.
     */
    public boolean isVip(Long customerId) {
        if (customerId == null) {
            return false;
        }
        boolean spentRule = vipMinTotalSpent > 0;
        boolean ordersRule = vipMinOrders > 0;
        if (!spentRule && !ordersRule) {
            return false; // tat ca hai nguong => khong xet VIP
        }

        LocalDateTime from = vipWindowDays > 0
                ? LocalDateTime.now().minusDays(vipWindowDays)
                : LocalDateTime.of(1970, 1, 1, 0, 0); // window <= 0: tinh toan bo lich su

        if (spentRule && orderRepository.sumCompletedSince(customerId, from) >= vipMinTotalSpent) {
            return true;
        }
        return ordersRule && orderRepository.countCompletedSince(customerId, from) >= vipMinOrders;
    }

    /**
     * Hang nay co duoc dung voucher danh cho {@code audience} khong.
     *
     * <p>VIP bao gom quyen loi cua khach cu: voucher {@code RETURNING} dung duoc
     * cho VIP. Chieu nguoc lai thi khong.
     */
    public static boolean tierMatches(Tier tier, Voucher.Audience audience) {
        if (audience == null || audience == Voucher.Audience.ALL) {
            return true;
        }
        if (tier == null) {
            return false; // chua dang nhap: chi voucher ALL
        }
        return switch (audience) {
            case NEW -> tier == Tier.NEW;
            case RETURNING -> tier == Tier.RETURNING || tier == Tier.VIP;
            case VIP -> tier == Tier.VIP;
            case ALL -> true;
        };
    }
}
