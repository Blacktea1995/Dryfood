package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.repository.VoucherRepository;
import com.evomap.dryfood.repository.VoucherUsageRepository;
import com.evomap.dryfood.service.VoucherTierService.Tier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Goi y ma giam gia cho mot gio hang, tach hai nhom: "Danh rieng cho ban" (theo
 * hang tai khoan) va "Khuyen mai chung" (ma cong khai).
 *
 * <p>Moi ma deu kem {@code eligible} va, khi khong dung duoc, mot ly do cu the de
 * giao dien hien thi thay vi doan. Mã tiet kiem nhat duoc danh dau {@code best}.
 *
 * <p>Quy tac da chon (ghi lai de nguoi doc khong phai suy luan):
 * <ul>
 *   <li>Mot don chi dung mot ma giam gia. He thong chua co phi ship rieng nen
 *       khong ton tai loai "mien phi van chuyen" de dung kem.</li>
 *   <li>Voucher danh rieng cho hang khac khong duoc tra ve cho nguoi khong du
 *       hang, ke ca khi biet ma - xem {@link #isVisibleTo(Voucher, Tier)}.</li>
 *   <li>{@code estimatedDiscount} tinh tren gio hien tai, chi khi duoc dung.</li>
 * </ul>
 */
@Service
public class VoucherSuggestionService {

    private final VoucherRepository voucherRepository;
    private final VoucherUsageRepository usageRepository;
    private final VoucherTierService tierService;

    public VoucherSuggestionService(VoucherRepository voucherRepository,
                                    VoucherUsageRepository usageRepository,
                                    VoucherTierService tierService) {
        this.voucherRepository = voucherRepository;
        this.usageRepository = usageRepository;
        this.tierService = tierService;
    }

    /**
     * Mot ma giam gia kem danh gia cho gio hien tai.
     *
     * @param eligible          dung duoc ngay bay gio hay khong
     * @param reason            ly do khong dung duoc (null neu eligible)
     * @param estimatedDiscount so tien du kien giam (0 neu khong duoc dung)
     * @param best              ma tiet kiem nhat trong cac ma dung duoc
     */
    public record Suggestion(
            String code,
            String name,
            String description,
            Voucher.Type type,
            Double value,
            Double maxDiscount,
            Double minOrder,
            LocalDate startDate,
            LocalDate endDate,
            Voucher.Audience audience,
            boolean eligible,
            String reason,
            double estimatedDiscount,
            boolean best
    ) {
    }

    /** Hai nhom ma giam gia tra ve cho giao dien. */
    public record SuggestionResult(
            Tier tier,
            String tierLabel,
            boolean signedIn,
            List<Suggestion> forYou,
            List<Suggestion> promotions
    ) {
    }

    /**
     * Goi y cho gio hang.
     *
     * @param customerId  null neu khach chua dang nhap
     * @param orderTotal  tam tinh cua gio (truoc giam gia)
     * @param paymentMethod phuong thuc thanh toan da chon (null = chua chon)
     */
    @Transactional(readOnly = true)
    public SuggestionResult suggest(Long customerId, double orderTotal, Object paymentMethod) {
        Tier tier = tierService.tierOf(customerId);

        List<Voucher> all = voucherRepository.findAllByOrderByIdDesc();
        List<Suggestion> forYou = new ArrayList<>();
        List<Suggestion> promotions = new ArrayList<>();

        for (Voucher v : all) {
            if (!isVisibleTo(v, tier)) {
                continue; // ma cua hang khac: khong lo ra ngoai
            }
            if (Boolean.FALSE.equals(v.getActive())) {
                continue; // ma da tat: khong hien thi voi bat ky ai
            }

            Suggestion s = evaluate(v, customerId, orderTotal, paymentMethod);
            if (v.getAudience() == null || v.getAudience() == Voucher.Audience.ALL) {
                promotions.add(s);
            } else {
                forYou.add(s);
            }
        }

        // Ma dung duoc len truoc, trong do tiet kiem nhieu nhat len dau.
        Comparator<Suggestion> byValue = Comparator
                .comparing(Suggestion::eligible).reversed()
                .thenComparing(Comparator.comparingDouble(Suggestion::estimatedDiscount).reversed());

        forYou.sort(byValue);
        promotions.sort(byValue);

        // Danh dau "tiet kiem nhat" tren toan bo cac ma dung duoc (ca hai nhom).
        markBest(forYou, promotions);

        return new SuggestionResult(tier, tierLabel(tier), customerId != null, forYou, promotions);
    }

    /**
     * Ma nay co duoc phep hien cho nguoi thuoc hang {@code tier} khong.
     *
     * <p>Day la cho chan ro ri thong tin: voucher danh rieng mot hang khong duoc
     * tra ve cho nguoi khong du hang, du ho doan dung ma.
     */
    public boolean isVisibleTo(Voucher voucher, Tier tier) {
        return VoucherTierService.tierMatches(tier, voucher.getAudience());
    }

    /** Danh gia mot ma cu the voi gio hang hien tai. */
    @Transactional(readOnly = true)
    public Suggestion evaluate(Voucher voucher, Long customerId, double orderTotal, Object paymentMethod) {
        String reason = reasonNotUsable(voucher, customerId, orderTotal, paymentMethod);
        boolean eligible = reason == null;
        double discount = eligible ? round(voucher.discountFor(orderTotal)) : 0;

        return new Suggestion(
                voucher.getCode(),
                voucher.getName() != null && !voucher.getName().isBlank() ? voucher.getName() : voucher.getCode(),
                voucher.getDescription(),
                voucher.getType(),
                voucher.getValue(),
                voucher.getMaxDiscount(),
                voucher.getMinOrder(),
                voucher.getStartDate(),
                voucher.getEndDate(),
                voucher.getAudience(),
                eligible,
                reason,
                discount,
                false
        );
    }

    /**
     * Ly do khong dung duoc, hoac null neu dung duoc.
     *
     * <p>Thu tu kiem tra co y: ly do dau tien tim thay la ly do hien thi, nen
     * kiem tra theo muc do "kho hieu nhat truoc" de cau thong bao huu ich.
     */
    public String reasonNotUsable(Voucher voucher, Long customerId, double orderTotal, Object paymentMethod) {
        LocalDate today = LocalDate.now();

        if (Boolean.FALSE.equals(voucher.getActive())) {
            return "Mã đã ngừng áp dụng";
        }
        if (voucher.getStartDate() != null && today.isBefore(voucher.getStartDate())) {
            return "Chưa đến thời gian áp dụng";
        }
        if (voucher.getEndDate() != null && today.isAfter(voucher.getEndDate())) {
            return "Mã đã hết hạn";
        }
        if (voucher.getQuantity() != null && voucher.getUsedCount() >= voucher.getQuantity()) {
            return "Đã hết lượt";
        }
        if (!VoucherTierService.tierMatches(tierService.tierOf(customerId), voucher.getAudience())) {
            return audienceReason(voucher.getAudience());
        }
        if (voucher.getApplicablePaymentMethod() != null && paymentMethod != null
                && !voucher.getApplicablePaymentMethod().name().equalsIgnoreCase(paymentMethod.toString())) {
            return "Chỉ áp dụng khi thanh toán bằng "
                    + paymentMethodLabel(voucher.getApplicablePaymentMethod());
        }
        if (voucher.getUsageLimitPerUser() != null && customerId != null) {
            long used = usageRepository.countByVoucherIdAndUserIdAndActiveTrue(voucher.getId(), customerId);
            if (used >= voucher.getUsageLimitPerUser()) {
                return "Bạn đã dùng hết lượt của mã này";
            }
        }
        if (voucher.getMinOrder() != null && orderTotal < voucher.getMinOrder()) {
            double missing = voucher.getMinOrder() - orderTotal;
            return "Cần mua thêm " + formatVnd(missing);
        }
        return null;
    }

    private static void markBest(List<Suggestion> a, List<Suggestion> b) {
        Suggestion best = null;
        for (List<Suggestion> list : List.of(a, b)) {
            for (Suggestion s : list) {
                if (s.eligible() && (best == null || s.estimatedDiscount() > best.estimatedDiscount())) {
                    best = s;
                }
            }
        }
        if (best == null || best.estimatedDiscount() <= 0) {
            return; // khong co ma nao tiet kiem duoc dong nao: khong gan nhan
        }
        replaceBest(a, best);
        replaceBest(b, best);
    }

    private static void replaceBest(List<Suggestion> list, Suggestion best) {
        for (int i = 0; i < list.size(); i++) {
            Suggestion s = list.get(i);
            if (s.code().equals(best.code()) && !s.best()) {
                list.set(i, new Suggestion(s.code(), s.name(), s.description(), s.type(), s.value(),
                        s.maxDiscount(), s.minOrder(), s.startDate(), s.endDate(), s.audience(),
                        s.eligible(), s.reason(), s.estimatedDiscount(), true));
            }
        }
    }

    private static String audienceReason(Voucher.Audience audience) {
        if (audience == null) {
            return "Mã không áp dụng cho tài khoản này";
        }
        return switch (audience) {
            case NEW -> "Chỉ dành cho khách mới";
            case RETURNING -> "Chỉ dành cho khách thân thiết";
            case VIP -> "Chỉ dành cho khách VIP";
            case ALL -> "Mã không áp dụng cho tài khoản này";
        };
    }

    private static String paymentMethodLabel(Object method) {
        String name = String.valueOf(method);
        return switch (name) {
            case "COD" -> "khi nhận hàng (COD)";
            case "TRANSFER", "BANK_TRANSFER" -> "chuyển khoản";
            default -> name;
        };
    }

    /** Nhan hien thi cho hang, de giao dien khong tu dich ma. */
    public static String tierLabel(Tier tier) {
        if (tier == null) {
            return "Khách";
        }
        return switch (tier) {
            case NEW -> "Khách mới";
            case RETURNING -> "Khách thân thiết";
            case VIP -> "VIP";
        };
    }

    private static double round(double v) {
        return Math.round(v);
    }

    private static String formatVnd(double amount) {
        return String.format("%,.0f", amount).replace(",", ".") + "đ";
    }
}
