package com.evomap.dryfood.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Sua du lieu cu sau khi nang cap schema, chay mot lan luc khoi dong.
 *
 * <p>Hien chi co mot viec: backfill cot {@code orders.version}.
 *
 * <p>Cot nay duoc them khi bat optimistic locking ({@code @Version}). Voi cac don
 * da co tu truoc, {@code ddl-auto=update} tao cot moi voi gia tri {@code NULL}.
 * Hibernate sinh cau {@code UPDATE ... WHERE id=? AND version=?} — voi gia tri
 * {@code NULL} thi dieu kien khong bao gio dung, cau lenh sua 0 dong va ca giao
 * dich bi rollback. Trieu chung rat kho doan: moi don cu deu tra 500
 * "Could not commit JPA transaction" o bat ky thao tac ghi nao, trong khi don tao
 * moi thi binh thuong.
 *
 * <p>Chay lai nhieu lan khong sao: dieu kien {@code IS NULL} khong con dong nao.
 */
@Component
public class SchemaFixups implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaFixups.class);

    private final JdbcTemplate jdbc;

    public SchemaFixups(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        backfillOrderVersion();
    }

    /**
     * Gan {@code version = 0} cho cac don cu con {@code NULL}.
     *
     * <p>Khong bao gio nem loi: mot su co o buoc don dep nay khong duoc lam ung
     * dung khong khoi dong duoc. Loi duoc ghi log o muc ERROR de con thay.
     */
    private void backfillOrderVersion() {
        try {
            int fixed = jdbc.update("UPDATE orders SET version = 0 WHERE version IS NULL");
            if (fixed > 0) {
                log.warn("[SchemaFixups] Da gan version = 0 cho {} don hang cu "
                        + "(truoc do NULL nen khong the cap nhat duoc).", fixed);
            }
        } catch (Exception e) {
            log.error("[SchemaFixups] Khong backfill duoc cot orders.version. "
                    + "Cac don cu se khong cap nhat duoc cho toi khi xu ly tay.", e);
        }
    }
}
