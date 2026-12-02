package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.repository.VoucherRepository;
import com.evomap.dryfood.repository.VoucherUsageRepository;
import com.evomap.dryfood.service.VoucherSuggestionService.Suggestion;
import com.evomap.dryfood.service.VoucherSuggestionService.SuggestionResult;
import com.evomap.dryfood.service.VoucherTierService.Tier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Kiem tra phan goi y voucher.
 *
 * <p>Dung mock cho repository va cho {@link VoucherTierService} de moi test chi
 * kiem tra MOT quy tac. Viec phan hang tu du lieu that duoc kiem tra rieng o
 * {@link VoucherTierServiceTest}.
 */
class VoucherSuggestionServiceTest {

    private VoucherRepository voucherRepository;
    private VoucherUsageRepository usageRepository;
    private VoucherTierService tierService;
    private VoucherSuggestionService service;

    @BeforeEach
    void setUp() {
        voucherRepository = mock(VoucherRepository.class);
        usageRepository = mock(VoucherUsageRepository.class);
        tierService = mock(VoucherTierService.class);
        service = new VoucherSuggestionService(voucherRepository, usageRepository, tierService);
        when(usageRepository.countByVoucherIdAndUserIdAndActiveTrue(anyLong(), anyLong())).thenReturn(0L);
    }

    // ---------- Tro giup tao du lieu ----------

    private static Voucher voucher(String code, Voucher.Audience audience, Voucher.Type type,
                                   double value, Double minOrder) {
        Voucher v = new Voucher();
        v.setId(Math.abs(code.hashCode()) + 1L);
        v.setCode(code);
        v.setAudience(audience);
        v.setType(type);
        v.setValue(value);
        v.setMinOrder(minOrder);
        v.setActive(true);
        v.setUsedCount(0);
        return v;
    }

    private void givenTier(Tier tier) {
        when(tierService.tierOf(any())).thenReturn(tier);
    }

    // ---------- Phan nhom ----------

    @Test
    @DisplayName("Voucher theo hang vao nhom 'danh rieng', ma chung vao nhom 'khuyen mai'")
    void splitsIntoTwoGroups() {
        givenTier(Tier.RETURNING);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(
                voucher("ALL10", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null),
                voucher("BACK20", Voucher.Audience.RETURNING, Voucher.Type.PERCENT, 20, null)));

        SuggestionResult result = service.suggest(7L, 500_000, Order.PaymentMethod.COD);

        assertEquals(1, result.forYou().size());
        assertEquals("BACK20", result.forYou().get(0).code());
        assertEquals(1, result.promotions().size());
        assertEquals("ALL10", result.promotions().get(0).code());
    }

    @Test
    @DisplayName("Khach chua dang nhap chi thay ma chung, khong thay ma theo hang")
    void anonymousSeesOnlyPublicVouchers() {
        when(tierService.tierOf(any())).thenReturn(null);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(
                voucher("ALL10", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null),
                voucher("VIP50", Voucher.Audience.VIP, Voucher.Type.PERCENT, 50, null),
                voucher("NEW30", Voucher.Audience.NEW, Voucher.Type.PERCENT, 30, null)));

        SuggestionResult result = service.suggest(null, 500_000, null);

        assertFalse(result.signedIn());
        assertTrue(result.forYou().isEmpty(), "khach chua dang nhap khong duoc thay ma rieng");
        assertEquals(1, result.promotions().size());
        assertEquals("ALL10", result.promotions().get(0).code());
    }

    @Test
    @DisplayName("Voucher da tat khong hien thi voi bat ky ai")
    void inactiveVoucherHidden() {
        givenTier(Tier.NEW);
        Voucher off = voucher("OFF", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null);
        off.setActive(false);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(off));

        SuggestionResult result = service.suggest(1L, 100_000, null);

        assertTrue(result.promotions().isEmpty());
    }

    @Test
    @DisplayName("VIP dung duoc ma cua khach cu; khach moi thi khong")
    void vipInheritsReturningAudience() {
        assertTrue(VoucherTierService.tierMatches(Tier.VIP, Voucher.Audience.RETURNING));
        assertTrue(VoucherTierService.tierMatches(Tier.VIP, Voucher.Audience.VIP));
        assertFalse(VoucherTierService.tierMatches(Tier.NEW, Voucher.Audience.RETURNING));
        assertFalse(VoucherTierService.tierMatches(Tier.NEW, Voucher.Audience.VIP));
        assertFalse(VoucherTierService.tierMatches(Tier.RETURNING, Voucher.Audience.VIP));
        assertTrue(VoucherTierService.tierMatches(Tier.RETURNING, Voucher.Audience.ALL));
        assertTrue(VoucherTierService.tierMatches(null, Voucher.Audience.ALL));
        assertFalse(VoucherTierService.tierMatches(null, Voucher.Audience.NEW));
    }

    // ---------- Ly do khong dung duoc ----------

    @Test
    @DisplayName("Duoi gia tri don toi thieu: bao so tien con thieu, khong chi bao 'khong hop le'")
    void belowMinOrderGivesShortfall() {
        Voucher v = voucher("MIN300", Voucher.Audience.ALL, Voucher.Type.AMOUNT, 30_000, 300_000d);

        String reason = service.reasonNotUsable(v, 1L, 200_000, null);

        assertNotNull(reason);
        assertTrue(reason.contains("100.000"), "phai neu so tien con thieu, nhan duoc: " + reason);
    }

    @Test
    @DisplayName("Ma het han co ly do rieng, khac voi ma chua toi ngay")
    void expiredAndNotStarted() {
        Voucher expired = voucher("OLD", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null);
        expired.setEndDate(LocalDate.now().minusDays(1));

        Voucher future = voucher("SOON", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null);
        future.setStartDate(LocalDate.now().plusDays(1));

        assertEquals("Mã đã hết hạn", service.reasonNotUsable(expired, 1L, 100_000, null));
        assertEquals("Chưa đến thời gian áp dụng", service.reasonNotUsable(future, 1L, 100_000, null));
    }

    @Test
    @DisplayName("Het luot phat hanh: bao 'da het luot'")
    void exhaustedQuantity() {
        Voucher v = voucher("FULL", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null);
        v.setQuantity(10);
        v.setUsedCount(10);

        assertEquals("Đã hết lượt", service.reasonNotUsable(v, 1L, 100_000, null));
    }

    @Test
    @DisplayName("Moi nguoi toi da N lan: dung du N lan thi bi tu choi")
    void perUserLimit() {
        Voucher v = voucher("ONCE", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null);
        v.setUsageLimitPerUser(1);
        when(usageRepository.countByVoucherIdAndUserIdAndActiveTrue(v.getId(), 5L)).thenReturn(1L);

        assertEquals("Bạn đã dùng hết lượt của mã này",
                service.reasonNotUsable(v, 5L, 100_000, null));
        // Nguoi khac van dung duoc.
        assertNull(service.reasonNotUsable(v, 6L, 100_000, null));
    }

    @Test
    @DisplayName("Voucher gioi han phuong thuc thanh toan chi dung voi phuong thuc do")
    void paymentMethodRestriction() {
        Voucher v = voucher("CK", Voucher.Audience.ALL, Voucher.Type.AMOUNT, 20_000, null);
        v.setApplicablePaymentMethod(Order.PaymentMethod.TRANSFER);

        assertNull(service.reasonNotUsable(v, 1L, 100_000, Order.PaymentMethod.TRANSFER));
        String reason = service.reasonNotUsable(v, 1L, 100_000, Order.PaymentMethod.COD);
        assertNotNull(reason);
        assertTrue(reason.contains("chuyển khoản"), "ly do phai neu phuong thuc, nhan duoc: " + reason);
    }

    // ---------- So tien va nhan 'best' ----------

    @Test
    @DisplayName("Ma phan tram bi chan tren boi maxDiscount")
    void percentIsCapped() {
        Voucher v = voucher("P50", Voucher.Audience.ALL, Voucher.Type.PERCENT, 50, null);
        v.setMaxDiscount(40_000d);

        Suggestion s = service.evaluate(v, 1L, 500_000, null);

        assertTrue(s.eligible());
        assertEquals(40_000d, s.estimatedDiscount(), 0.001);
    }

    @Test
    @DisplayName("Ma khong dung duoc thi so tien du kien giam bang 0")
    void ineligibleHasZeroDiscount() {
        Voucher v = voucher("MIN900", Voucher.Audience.ALL, Voucher.Type.AMOUNT, 50_000, 900_000d);

        Suggestion s = service.evaluate(v, 1L, 100_000, null);

        assertFalse(s.eligible());
        assertEquals(0d, s.estimatedDiscount(), 0.001);
        assertNotNull(s.reason());
    }

    @Test
    @DisplayName("Nhan 'best' chi gan cho mot ma, la ma tiet kiem nhat trong cac ma dung duoc")
    void bestFlagMarksSingleBest() {
        givenTier(Tier.RETURNING);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(
                voucher("ALL10", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null),
                voucher("BACK50", Voucher.Audience.RETURNING, Voucher.Type.PERCENT, 50, null),
                voucher("ALL5", Voucher.Audience.ALL, Voucher.Type.PERCENT, 5, null)));

        SuggestionResult result = service.suggest(3L, 1_000_000, null);

        long bestCount = result.forYou().stream().filter(Suggestion::best).count()
                + result.promotions().stream().filter(Suggestion::best).count();
        assertEquals(1, bestCount, "chi duoc co dung mot ma duoc danh dau best");
        assertEquals("BACK50", result.forYou().get(0).code());
        assertTrue(result.forYou().get(0).best());
    }

    @Test
    @DisplayName("Khong ma nao dung duoc thi khong gan nhan 'best' nao")
    void noBestWhenNothingEligible() {
        givenTier(Tier.NEW);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(
                voucher("BIG", Voucher.Audience.ALL, Voucher.Type.AMOUNT, 50_000, 900_000d)));

        SuggestionResult result = service.suggest(1L, 100_000, null);

        assertTrue(result.promotions().stream().noneMatch(Suggestion::best));
    }

    @Test
    @DisplayName("Ma dung duoc xep truoc ma khong dung duoc trong cung nhom")
    void eligibleSortedFirst() {
        givenTier(Tier.NEW);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(
                voucher("BIG", Voucher.Audience.ALL, Voucher.Type.AMOUNT, 50_000, 900_000d),
                voucher("SMALL", Voucher.Audience.ALL, Voucher.Type.AMOUNT, 10_000, null)));

        SuggestionResult result = service.suggest(1L, 100_000, null);

        assertTrue(result.promotions().get(0).eligible());
        assertEquals("SMALL", result.promotions().get(0).code());
        assertFalse(result.promotions().get(1).eligible());
    }

    @Test
    @DisplayName("Ten hien thi: dung 'name' neu co, khong thi lay 'code'")
    void fallsBackToCodeAsName() {
        Voucher v = voucher("NO_NAME", Voucher.Audience.ALL, Voucher.Type.PERCENT, 10, null);
        when(voucherRepository.findAllByOrderByIdDesc()).thenReturn(List.of(v));

        Suggestion s = service.suggest(1L, 100_000, null).promotions().get(0);

        assertEquals("NO_NAME", s.name());
    }
}
