package com.evomap.dryfood.service;

import com.evomap.dryfood.model.Order;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request tao don hang moi.
 *
 * <p>Hai truong {@code returnPolicyAccepted} va {@code returnPolicyVersion} duoc
 * them cho chuc nang chinh sach doi tra. Chung de dang nullable va bo qua duoc:
 * don do nhan vien tao trong trang quan tri khong di qua buoc khach doc chinh
 * sach, nen khong the bat buoc o tang service (se lam hong chuc nang dang chay).
 * Rang buoc "bat buoc phai dong y" duoc ap dung o controller, chi voi request cua
 * khach hang.
 */
public record OrderRequest(
        Long customerId,
        String note,
        @NotEmpty(message = "Don hang phai co it nhat 1 san pham")
        @Valid
        List<ItemRequest> items,
        Order.PaymentMethod paymentMethod,
        String voucherCode,
        /**
         * Dia chi giao hang khach nhap o buoc thanh toan.
         *
         * <p>Truoc day truong nay khong ton tai nen dia chi khach vua nhap bi bo qua
         * va don luon lay dia chi trong ho so - khach doi dia chi nhan hang van bi
         * giao ve dia chi cu, va ban do tinh duong toi mot noi khac.
         *
         * <p>Null hoac rong thi lui ve dia chi ho so, giu nguyen hanh vi cu cho
         * client chua gui truong nay.
         */
        String deliveryAddress,
        /** Khach da tick dong y chinh sach doi tra. Null voi don do nhan vien tao. */
        Boolean returnPolicyAccepted,
        /** Phien ban chinh sach khach da xem; server tu dien tu cau hinh, khong tin client. */
        String returnPolicyVersion
) {
    public OrderRequest(Long customerId, String note, List<ItemRequest> items) {
        this(customerId, note, items, Order.PaymentMethod.COD, null, null, null, null);
    }

    public OrderRequest(Long customerId, String note, List<ItemRequest> items,
                        Order.PaymentMethod paymentMethod, String voucherCode) {
        this(customerId, note, items, paymentMethod, voucherCode, null, null, null);
    }

    public OrderRequest(Long customerId, String note, List<ItemRequest> items,
                        Order.PaymentMethod paymentMethod, String voucherCode,
                        Boolean returnPolicyAccepted, String returnPolicyVersion) {
        this(customerId, note, items, paymentMethod, voucherCode, null,
                returnPolicyAccepted, returnPolicyVersion);
    }

    public record ItemRequest(
            @NotNull(message = "productId khong duoc de trong") Long productId,
            @NotNull(message = "So luong khong duoc de trong") Integer quantity
    ) {
    }
}
