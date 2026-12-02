package com.evomap.dryfood;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Ung dung backend Dryfood.
 *
 * <p>{@code @EnableScheduling} bat cho tac vu huy don chuyen khoan qua han. Tac vu
 * do van tu tat theo cau hinh ({@code payment.transfer.expire-minutes=0}), nen bat
 * scheduler khong lam gi chay ngam mac dinh.
 */
@SpringBootApplication
@EnableScheduling
public class DryfoodApplication {

    public static void main(String[] args) {
        SpringApplication.run(DryfoodApplication.class, args);
    }
}
