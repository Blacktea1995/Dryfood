package com.evomap.dryfood.exception;

/**
 * Da xac thuc duoc nguoi dung nhung ho khong co quyen tren tai nguyen nay
 * (vi du: khach A huy don cua khach B). Tra ve HTTP 403.
 *
 * <p>Khac voi {@link UnauthorizedException} (401 - chua dang nhap / token het han).
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
