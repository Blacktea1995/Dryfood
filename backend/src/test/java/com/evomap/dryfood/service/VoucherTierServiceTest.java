package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.service.VoucherTierService.Tier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Kiem tra phan hang tai khoan tren du lieu that (H2), khong mock.
 *
 * <p>Dieu quan trong nhat can chung minh: don da huy va don chua giao KHONG duoc
 * tinh. Neu chi kiem tra bang mock thi loi "dem ca don huy" se lot qua.
 */
@DataJpaTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "tier.vip.min-total-spent=2000000",
        "tier.vip.min-orders=5",
        "tier.vip.window-days=365"
})
class VoucherTierServiceTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private OrderRepository orderRepository;

    private VoucherTierService newService(double minSpent, int minOrders, int windowDays) {
        return new VoucherTierService(orderRepository, minSpent, minOrders, windowDays);
    }

    private Customer givenCustomer(String email) {
        Customer c = new Customer("Khach " + email, email, "0900000000", "Hanoi");
        return em.persistAndFlush(c);
    }

    private void givenOrder(Customer c, double total, Order.Status status) {
        Order o = new Order();
        o.setOrderCode("ORD-" + System.nanoTime());
        o.setCustomer(c);
        o.setTotalAmount(total);
        o.setStatus(status);
        o.setPaymentMethod(Order.PaymentMethod.COD);
        em.persistAndFlush(o);
    }

    @Test
    @DisplayName("Khong co don nao: khach moi")
    void noOrdersIsNew() {
        Customer c = givenCustomer("new@test.vn");
        assertEquals(Tier.NEW, newService(2_000_000, 5, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Mot don hoan tat: khach cu")
    void oneDeliveredIsReturning() {
        Customer c = givenCustomer("returning@test.vn");
        givenOrder(c, 100_000, Order.Status.DELIVERED);

        assertEquals(Tier.RETURNING, newService(2_000_000, 5, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Don da huy khong duoc tinh: van la khach moi")
    void cancelledOrdersExcluded() {
        Customer c = givenCustomer("cancelled@test.vn");
        givenOrder(c, 5_000_000, Order.Status.CANCELLED);
        givenOrder(c, 5_000_000, Order.Status.CANCELLED);

        assertEquals(Tier.NEW, newService(2_000_000, 5, 365).tierOf(c.getId()),
                "don huy khong duoc tinh vao hang");
    }

    @Test
    @DisplayName("Don dang giao chua phai hoan tat: khong duoc tinh")
    void shippingNotCounted() {
        Customer c = givenCustomer("shipping@test.vn");
        givenOrder(c, 5_000_000, Order.Status.SHIPPING);
        givenOrder(c, 5_000_000, Order.Status.CONFIRMED);
        givenOrder(c, 3_000_000, Order.Status.PENDING);

        assertEquals(Tier.NEW, newService(2_000_000, 5, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Dat nguong chi tieu: thanh VIP")
    void vipBySpending() {
        Customer c = givenCustomer("vip-spend@test.vn");
        givenOrder(c, 1_200_000, Order.Status.DELIVERED);
        givenOrder(c, 1_200_000, Order.Status.DELIVERED);

        assertEquals(Tier.VIP, newService(2_000_000, 5, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Dat nguong so don: thanh VIP du chi tieu thap")
    void vipByOrderCount() {
        Customer c = givenCustomer("vip-orders@test.vn");
        for (int i = 0; i < 5; i++) {
            givenOrder(c, 50_000, Order.Status.DELIVERED);
        }

        assertEquals(Tier.VIP, newService(2_000_000, 5, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Nguong chi tieu tinh tren don hoan tat, don huy khong day tong len")
    void cancelledDoesNotPushSpendingOverThreshold() {
        Customer c = givenCustomer("mixed@test.vn");
        givenOrder(c, 1_500_000, Order.Status.DELIVERED);
        givenOrder(c, 1_500_000, Order.Status.CANCELLED);

        // Tong that chi 1.5tr < 2tr -> khong VIP; neu dem ca don huy thi se thanh 3tr.
        assertEquals(Tier.RETURNING, newService(2_000_000, 5, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Ca hai nguong <= 0: tat xet VIP, khach chi tieu cao nhat van la khach cu")
    void vipDisabledWhenThresholdsOff() {
        Customer c = givenCustomer("novip@test.vn");
        givenOrder(c, 100_000_000, Order.Status.DELIVERED);

        assertEquals(Tier.RETURNING, newService(0, 0, 365).tierOf(c.getId()));
    }

    @Test
    @DisplayName("Chua dang nhap: khong co hang")
    void anonymousHasNoTier() {
        assertNull(newService(2_000_000, 5, 365).tierOf(null));
    }

    @Test
    @DisplayName("Nhan hien thi cho tung hang")
    void tierLabels() {
        assertEquals("Khách mới", VoucherSuggestionService.tierLabel(Tier.NEW));
        assertEquals("Khách thân thiết", VoucherSuggestionService.tierLabel(Tier.RETURNING));
        assertEquals("VIP", VoucherSuggestionService.tierLabel(Tier.VIP));
        assertEquals("Khách", VoucherSuggestionService.tierLabel(null));
    }
}
