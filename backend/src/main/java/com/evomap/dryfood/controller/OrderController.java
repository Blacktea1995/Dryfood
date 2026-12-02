package com.evomap.dryfood.controller;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.User;
import com.evomap.dryfood.service.OrderCancellationService;
import com.evomap.dryfood.service.OrderDeliveryService;
import com.evomap.dryfood.service.OrderRequest;
import com.evomap.dryfood.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173"})
public class OrderController {

    private final OrderService orderService;
    private final OrderCancellationService cancellationService;
    private final OrderDeliveryService deliveryService;

    public OrderController(OrderService orderService,
                          OrderCancellationService cancellationService,
                          OrderDeliveryService deliveryService) {
        this.orderService = orderService;
        this.cancellationService = cancellationService;
        this.deliveryService = deliveryService;
    }

    @GetMapping
    public Object list(@RequestParam(required = false) String status,
                       @RequestParam(required = false) String paymentStatus,
                       @RequestParam(required = false) Integer page,
                       @RequestParam(required = false) Integer size,
                       @RequestAttribute("user") User user) {
        if (user.getRole() == User.Role.CUSTOMER) {
            return orderService.findByCustomer(user.getCustomerId(), status);
        }
        // Loc theo trang thai thanh toan: nhan vien can thay don "cho doi soat
        // chuyen khoan" truoc tien. Chi ap dung cho man hinh quan ly.
        if (paymentStatus != null && !paymentStatus.isBlank()) {
            return orderService.findByPaymentStatus(paymentStatus);
        }
        return orderService.findAllWithPage(status, page, size);
    }

    @GetMapping("/{id}")
    public Order get(@PathVariable Long id, @RequestAttribute("user") User user) {
        Order order = orderService.findById(id);
        if (user.getRole() == User.Role.CUSTOMER && !user.getCustomerId().equals(order.getCustomer().getId())) {
            throw new com.evomap.dryfood.exception.NotFoundException("Khong tim thay don hang id=" + id);
        }
        return order;
    }

    @PostMapping
    public ResponseEntity<Order> create(@Valid @RequestBody OrderRequest request,
                                        @RequestAttribute("user") User user) {
        if (user.getRole() == User.Role.CUSTOMER) {
            // Khach hang chi dat hang bang chinh tai khoan cua minh.
            // Phai giu lai paymentMethod / voucherCode / vet dong y chinh sach:
            // ban cu tao lai request chi voi 3 truong nen da lam mat phuong thuc
            // thanh toan va ma giam gia khach chon o checkout.
            if (!Boolean.TRUE.equals(request.returnPolicyAccepted())) {
                throw new BadRequestException(
                        "Vui lòng đọc và đồng ý chính sách đổi trả trước khi đặt hàng.");
            }
            request = new OrderRequest(
                    user.getCustomerId(),
                    request.note(),
                    request.items(),
                    request.paymentMethod(),
                    request.voucherCode(),
                    request.deliveryAddress(),
                    request.returnPolicyAccepted(),
                    request.returnPolicyVersion());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(request));
    }

    @PutMapping("/{id}/status")
    public Order updateStatus(@PathVariable Long id, @RequestBody StatusUpdate body,
                              @RequestAttribute("user") User user) {
        return orderService.updateStatus(id, body.status(), body.note(),
                com.evomap.dryfood.model.OrderStatusHistory.Actor.STAFF, user.getName());
    }

    @GetMapping("/{id}/timeline")
    public List<com.evomap.dryfood.model.OrderStatusHistory> timeline(@PathVariable Long id,
                                                                      @RequestAttribute("user") User user) {
        Order order = orderService.findById(id);
        if (user.getRole() == User.Role.CUSTOMER && !user.getCustomerId().equals(order.getCustomer().getId())) {
            throw new com.evomap.dryfood.exception.NotFoundException("Khong tim thay don hang id=" + id);
        }
        return orderService.timeline(id);
    }

    /**
     * Khach tu huy don cua minh.
     *
     * <p>Dung POST chu khong phai DELETE: DELETE tren /api/orders/** da bi khoa cho
     * quan tri tu truoc, va huy don khong phai xoa du lieu — don van con de doi
     * soat, chi doi trang thai.
     *
     * <p>Ma loi: 403 khong phai chu don, 409 don khong con huy duoc (kem trang thai
     * hien tai), 404 khong co don.
     */
    @PostMapping("/{id}/cancel")
    public Order cancel(@PathVariable Long id,
                        @RequestBody(required = false) CancelRequest body,
                        @RequestAttribute("user") User user) {
        if (user.getRole() != User.Role.CUSTOMER) {
            throw new BadRequestException(
                    "Tài khoản nhân viên hủy đơn ở trang quản lý đơn, không dùng đường dẫn này.");
        }
        String reason = body == null ? null : body.reason();
        String note = body == null ? null : body.note();
        return cancellationService.cancelByCustomer(id, user.getCustomerId(), reason, note);
    }

    /** Ly do huy don do khach chon. */
    public record CancelRequest(String reason, String note) {
    }

    /**
     * Nhan vien xac nhan don hang.
     *
     * <p>Sau khi goi thanh cong, don KHONG con o trang thai "Cho xac nhan" ma da
     * sang "Dang giao" va co san moc gio tu dong chuyen "Da giao". Do la yeu cau
     * nghiep vu: khong bat nhan vien bam them buoc nao. Khach van thay du hai moc
     * "Da xac nhan" va "Dang giao" trong dong thoi gian vi ca hai duoc ghi lich su.
     *
     * <p>Bao mat hai lop: {@code AuthInterceptor} chan moi POST ket thuc bang
     * {@code /confirm} khong phai admin, va o day kiem tra lai lan nua. Mot lop
     * khong du — mot thay doi nho trong interceptor la du de khach tu xac nhan don
     * cua minh va tu day no sang "Da giao".
     *
     * <p>Ma loi: 403 khong phai admin, 404 khong co don, 409 don khong con o trang
     * thai cho xac nhan (kem trang thai hien tai).
     */
    @PostMapping("/{id}/confirm")
    public Order confirm(@PathVariable Long id, @RequestAttribute("user") User user) {
        if (user.getRole() != User.Role.ADMIN) {
            throw new BadRequestException(
                    "Chỉ nhân viên mới được xác nhận đơn hàng.");
        }
        return deliveryService.confirm(id, user.getName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        orderService.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record StatusUpdate(String status, String note) {
        public StatusUpdate(String status) {
            this(status, null);
        }
    }
}
