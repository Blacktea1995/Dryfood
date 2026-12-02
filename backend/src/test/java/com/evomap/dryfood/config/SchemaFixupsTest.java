package com.evomap.dryfood.config;

import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.repository.CustomerRepository;
import com.evomap.dryfood.repository.OrderRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Kiem tra viec backfill cot orders.version.
 *
 * <p>Loi that da gap tren MySQL: don cu co version = NULL nen moi UPDATE deu sua
 * 0 dong va ca giao dich bi rollback. Test nay dung lai dung tinh huong do tren H2
 * de neu ai do xoa buoc backfill thi co test bao ngay, thay vi phat hien qua mot
 * loi 500 kho doan tren may khach.
 */
@DataJpaTest
@ActiveProfiles("test")
class SchemaFixupsTest {

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private OrderRepository orderRepository;

    /**
     * Tao mot don roi go {@code NULL} vao version, mo phong don co truoc khi
     * them optimistic locking.
     */
    private Order legacyOrder(String code, Long version) {
        Customer c = customerRepository.save(new Customer("Khach " + code, code + "@test.vn", null, null));
        Order o = new Order(c);
        o.setTotalAmount(100_000.0);
        o.setStatus(Order.Status.DELIVERED);
        Order saved = orderRepository.save(o);
        jdbc.update("UPDATE orders SET order_code = ?, version = ? WHERE id = ?",
                code, version, saved.getId());
        return saved;
    }

    @Test
    @DisplayName("Backfill gan version = 0 cho don cu va giu nguyen don da co version")
    void backfillsNullVersionsOnly() {
        Order legacy = legacyOrder("DH-CU-1", null);
        Order current = legacyOrder("DH-MOI-2", 7L);

        new SchemaFixups(jdbc).run(null);

        assertEquals(0L, jdbc.queryForObject(
                "SELECT version FROM orders WHERE id = ?", Long.class, legacy.getId()));
        assertEquals(7L, jdbc.queryForObject(
                "SELECT version FROM orders WHERE id = ?", Long.class, current.getId()),
                "don da co version thi phai giu nguyen, khong reset ve 0");
    }

    @Test
    @DisplayName("Chay lai lan hai khong loi va khong doi du lieu")
    void isIdempotent() {
        Order legacy = legacyOrder("DH-CU-3", null);

        SchemaFixups fixups = new SchemaFixups(jdbc);
        fixups.run(null);
        fixups.run(null);

        assertEquals(0L, jdbc.queryForObject(
                "SELECT version FROM orders WHERE id = ?", Long.class, legacy.getId()));
    }
}
