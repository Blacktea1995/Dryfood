package com.evomap.dryfood.exception;

/**
 * Yeu cau bi tu choi vi trang thai hien tai cua du lieu khong cho phep
 * (vi du: huy mot don da giao cho don vi van chuyen). Tra ve HTTP 409.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
