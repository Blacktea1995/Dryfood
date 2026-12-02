package com.evomap.dryfood.controller;

import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.ShipperLocation;
import com.evomap.dryfood.model.User;
import com.evomap.dryfood.service.OrderService;
import com.evomap.dryfood.service.TrackingService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Theo doi don hang tren ban do (chuc nang 3).
 *
 * <p>Ba duong vao, ba muc quyen khac nhau:
 * <ul>
 *   <li>{@code GET /{id}/tracking} — chu don hoac nhan vien. Tra vi tri kho, diem
 *       giao, vi tri shipper, tuyen duong va dong thoi gian.
 *   <li>{@code POST /{id}/delivery-point} — chu don tu ghim toa do khi dia chi
 *       khong geocode duoc.
 *   <li>{@code POST /{id}/shipper-location} — chi nhan vien, va bi chan o
 *       {@code AuthInterceptor} truoc khi vao day.
 * </ul>
 *
 * <p>Dung POST cho ca hai thao tac ghi vi {@code AuthInterceptor} chan PUT tren
 * {@code /api/orders/**} cho khach — do la quy uoc da co de khach khong tu doi
 * duoc trang thai don.
 */
@RestController
@RequestMapping("/api/orders")
public class TrackingController {

    private final OrderService orderService;
    private final TrackingService trackingService;

    public TrackingController(OrderService orderService, TrackingService trackingService) {
        this.orderService = orderService;
        this.trackingService = trackingService;
    }

    /**
     * Du lieu theo doi cua mot don.
     *
     * <p>Khach chi xem duoc don cua minh. Tra 404 (khong phai 403) khi don cua
     * nguoi khac, de khong xac nhan rang ma don do co ton tai.
     */
    @GetMapping("/{id}/tracking")
    public TrackingService.TrackingView tracking(@PathVariable Long id,
                                                @RequestAttribute("user") User user) {
        Order order = loadForUser(id, user);
        // Don cu (tao truoc khi bat geocode, hoac luc mang hong) nam lai vinh vien o
        // trang thai "chua xac dinh khoang cach". Khong ai bam nut gi de sua, nen
        // phai tu va ngay tai day truoc khi dung du lieu tra ve.
        if (trackingService.refreshDeliveryEstimate(order)) {
            order = orderService.save(order);
        }
        List<OrderStatusHistory> history = orderService.timeline(id);
        return trackingService.build(order, history);
    }

    /** Toa do khach tu ghim tren ban do, khi dia chi khong tu geocode duoc. */
    @PostMapping("/{id}/delivery-point")
    public TrackingService.TrackingView setDeliveryPoint(@PathVariable Long id,
                                                        @RequestBody DeliveryPoint body,
                                                        @RequestAttribute("user") User user) {
        Order order = loadForUser(id, user);
        trackingService.setDeliveryPoint(order, body.lat(), body.lng(), body.address());
        orderService.save(order);
        List<OrderStatusHistory> history = orderService.timeline(id);
        return trackingService.build(order, history);
    }

    /** Nguoi giao hang cap nhat vi tri. Chi nhan vien, va chi khi don dang giao. */
    @PostMapping("/{id}/shipper-location")
    public TrackingService.TrackingView updateShipperLocation(@PathVariable Long id,
                                                             @RequestBody ShipperPoint body,
                                                             @RequestAttribute("user") User user) {
        Order order = orderService.findById(id);
        ShipperLocation saved = trackingService.updateShipperLocation(
                order, body.lat(), body.lng(), body.shipperName(), body.shipperPhone());
        trackingService.requireFound(order, id);
        List<OrderStatusHistory> history = orderService.timeline(id);
        TrackingService.TrackingView view = trackingService.build(order, history);
        // Tra kem ten nguoi vua cap nhat de giao dien khong phai doan.
        return new TrackingService.TrackingView(
                view.orderId(), view.orderCode(), view.status(), view.statusLabel(),
                view.timeline(), view.shop(), view.delivery(), view.shipper(), view.route(),
                view.simulation(),
                TrackingService.humanAge(saved.getUpdatedAt()),
                view.notices(),
                view.shipment());
    }

    /**
     * Duong mo phong vi tri shipper, CHI de trinh dien.
     *
     * <p>Nam sau mot endpoint rieng va mot co cau hinh rieng de khong the bat tinh
     * tren duong chay that. Tra 400 khi co tat — va giao dien da gan nhan "Vi tri
     * mo phong" tu co {@code simulation} trong du lieu tra ve.
     *
     * @param progress 0..1 theo tuyen tu kho toi diem giao
     */
    @PostMapping("/{id}/simulate-shipper")
    public TrackingService.TrackingView simulateShipper(@PathVariable Long id,
                                                       @RequestParam(defaultValue = "0.5") double progress) {
        Order order = orderService.findById(id);
        trackingService.simulateShipperLocation(order, progress);
        List<OrderStatusHistory> history = orderService.timeline(id);
        return trackingService.build(order, history);
    }

    /**
     * Tim don va kiem tra quyen xem.
     *
     * <p>Nhan vien xem duoc moi don; khach chi don cua minh.
     */
    private Order loadForUser(Long id, User user) {
        Order order;
        try {
            order = orderService.findById(id);
        } catch (NotFoundException e) {
            throw new NotFoundException("Không tìm thấy đơn hàng id=" + id);
        }
        if (user.getRole() != User.Role.ADMIN
                && !java.util.Objects.equals(user.getCustomerId(), order.getCustomer().getId())) {
            throw new NotFoundException("Không tìm thấy đơn hàng id=" + id);
        }
        return order;
    }

    /** Toa do diem giao do khach gui. */
    public record DeliveryPoint(Double lat, Double lng, String address) {
    }

    /** Vi tri nguoi giao hang do nhan vien gui. */
    public record ShipperPoint(Double lat, Double lng, String shipperName, String shipperPhone) {
    }
}
