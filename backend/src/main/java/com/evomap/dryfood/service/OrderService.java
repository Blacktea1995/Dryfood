package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.BadRequestException;
import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Customer;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.Status;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.model.OrderItem;
import com.evomap.dryfood.model.Product;
import com.evomap.dryfood.model.Voucher;
import com.evomap.dryfood.model.VoucherUsage;
import com.evomap.dryfood.repository.CustomerRepository;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.repository.OrderStatusHistoryRepository;
import com.evomap.dryfood.repository.ProductRepository;
import com.evomap.dryfood.repository.VoucherRepository;
import com.evomap.dryfood.repository.VoucherUsageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class OrderService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final VoucherRepository voucherRepository;
    private final VoucherUsageRepository voucherUsageRepository;
    private final VoucherSuggestionService voucherSuggestionService;
    private final ReturnPolicyService returnPolicyService;
    private final OrderCancellationService cancellationService;
    private final TrackingService trackingService;
    /**
     * Dùng để tính ETA khi đơn được đưa sang "Đang giao" bằng đường thủ công
     * ({@code PUT /api/orders/{id}/status}). Đường chính là
     * {@code POST /api/orders/{id}/confirm} trong {@link OrderDeliveryService}.
     *
     * <p>Có thể null: các bài test dựng {@code OrderService} trực tiếp không cần
     * chức năng này. Khi null thì đường thủ công giữ nguyên hành vi cũ.
     */
    private final DeliveryEstimateService estimateService;

    public OrderService(OrderRepository orderRepository,
                        CustomerRepository customerRepository,
                        ProductRepository productRepository,
                        OrderStatusHistoryRepository historyRepository,
                        VoucherRepository voucherRepository,
                        VoucherUsageRepository voucherUsageRepository,
                        VoucherSuggestionService voucherSuggestionService,
                        ReturnPolicyService returnPolicyService,
                        OrderCancellationService cancellationService,
                        TrackingService trackingService,
                        DeliveryEstimateService estimateService) {
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
        this.voucherRepository = voucherRepository;
        this.voucherUsageRepository = voucherUsageRepository;
        this.voucherSuggestionService = voucherSuggestionService;
        this.returnPolicyService = returnPolicyService;
        this.cancellationService = cancellationService;
        this.trackingService = trackingService;
        this.estimateService = estimateService;
    }

    public List<Order> findAll(String status) {
        return findAllWithPage(status, null, null).orders();
    }

    /** Ket qua phan trang don hang. */
    public record PageOrders(List<Order> orders, long total, int page, int size) {
    }

    /**
     * Tim don (loc theo trang thai) + phan trang. Khi khong truyen page/size
     * thi tra toan bo (tuong thich nguoc), nguoc lai chi tra 1 trang.
     * Luon eager-fetch items + customer (JOIN FETCH) de tranh N+1 lazy.
     */
    public PageOrders findAllWithPage(String status, Integer page, Integer size) {
        if (page == null || size == null) {
            List<Order> base;
            if (status != null && !status.isBlank()) {
                try {
                    Status s = Status.valueOf(status.trim().toUpperCase());
                    base = orderRepository.findByStatusWithItems(s);
                } catch (IllegalArgumentException ex) {
                    throw new BadRequestException("Trang thai khong hop le: " + status);
                }
            } else {
                base = orderRepository.findAllWithItems();
            }
            return new PageOrders(base, base.size(), 0, base.size());
        }

        // Phan trang 2 buoc: (1) LIMIT nhanh tren bang orders de lay id 1 trang,
        // (2) fetch dung cac don do kem items+customer (IN :ids) - khong quet het items.
        int p = Math.max(0, page);
        int s = Math.max(1, Math.min(size, 200));
        List<Order> orders;
        if (status != null && !status.isBlank()) {
            try {
                Status st = Status.valueOf(status.trim().toUpperCase());
                List<Long> ids = orderRepository.findPageIdsByStatus(st.name(), s, p * s);
                orders = ids.isEmpty() ? List.of() : orderRepository.findByIdsWithItems(ids);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Trang thai khong hop le: " + status);
            }
        } else {
            List<Long> ids = orderRepository.findPageIds(s, p * s);
            orders = ids.isEmpty() ? List.of() : orderRepository.findByIdsWithItems(ids);
        }
        long total = (status != null && !status.isBlank())
                ? orderRepository.countByStatus(Status.valueOf(status.trim().toUpperCase()))
                : orderRepository.count();
        return new PageOrders(orders, total, p, s);
    }

    /**
     * Danh sach don hang cua mot khach hang (dung cho tai khoan CUSTOMER).
     */
    public List<Order> findByCustomer(Long customerId, String status) {
        if (customerId == null) {
            throw new BadRequestException("Tai khoan khong lien ket voi khach hang");
        }
        if (status != null && !status.isBlank()) {
            try {
                Status s = Status.valueOf(status.trim().toUpperCase());
                return orderRepository.findByCustomerIdAndStatusOrderByCreatedAtDesc(customerId, s);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Trang thai khong hop le: " + status);
            }
        }
        return orderRepository.findByCustomerIdWithItems(customerId);
    }

    /**
     * Loc don theo trang thai thanh toan (man hinh quan ly don).
     *
     * <p>Nhan chuoi de tra 400 ro rang khi gia tri sai, thay vi de tang du lieu
     * nem loi 500.
     */
    public List<Order> findByPaymentStatus(String paymentStatus) {
        Order.PaymentStatus st;
        try {
            st = Order.PaymentStatus.valueOf(paymentStatus.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Trang thai thanh toan khong hop le: " + paymentStatus);
        }
        return orderRepository.findByPaymentStatusWithItems(st);
    }

    public Order findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Khong tim thay don hang id=" + id));
    }

    /**
     * Luu lai don sau khi sua truc tiep tren entity.
     *
     * <p>Chi de cac thao tac phu (vi du luu toa do diem giao) dung chung mot cho,
     * khong de controller tu goi repository.
     */
    @Transactional
    public Order save(Order order) {
        return orderRepository.save(order);
    }

    /**
     * Dong thoi gian cua don.
     *
     * <p>Don tao truoc khi co bang lich su se khong co dong nao. Khi do dung mot
     * dong duy nhat tu trang thai + ngay tao hien co de trang theo doi khong bi
     * trong, thay vi bia ra cac moc khong co that.
     */
    public List<OrderStatusHistory> timeline(Long orderId) {
        List<OrderStatusHistory> rows = historyRepository.findByOrderIdOrderByCreatedAtAsc(orderId);
        if (!rows.isEmpty()) {
            return rows;
        }
        Order order = findById(orderId);
        OrderStatusHistory synthesized = new OrderStatusHistory(
                order,
                order.getStatus(),
                "Trạng thái ghi nhận từ đơn cũ (chưa có lịch sử chi tiết)",
                OrderStatusHistory.Actor.SYSTEM,
                null);
        synthesized.setCreatedAt(order.getCreatedAt());
        return List.of(synthesized);
    }

    /**
     * Tao don hang: kiem tra ton kho, tru stock, tinh tong tien, ap dung voucher,
     * ghi lai moc trang thai ban dau va hut hang.
     */
    @Transactional
    public Order create(OrderRequest request) {
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new NotFoundException("Khong tim thay khach hang id=" + request.customerId()));

        Order order = new Order(customer);
        order.setNote(request.note());

        Order.PaymentMethod paymentMethod = request.paymentMethod() == null
                ? Order.PaymentMethod.COD
                : request.paymentMethod();
        order.setPaymentMethod(paymentMethod);

        // Vết đồng ý chính sách đổi trả. Phien ban do server tu dien tu cau hinh,
        // khong lay tu client: neu tin client thi khach co the gui phien ban gia.
        if (Boolean.TRUE.equals(request.returnPolicyAccepted())) {
            order.setReturnPolicyAccepted(true);
            order.setReturnPolicyVersion(returnPolicyService.version());
            order.setReturnPolicyAcceptedAt(LocalDateTime.now());
        }

        for (OrderRequest.ItemRequest itemReq : request.items()) {
            Product product = productRepository.findById(itemReq.productId())
                    .orElseThrow(() -> new NotFoundException("Khong tim thay san pham id=" + itemReq.productId()));

            int qty = itemReq.quantity();
            if (qty <= 0) {
                throw new BadRequestException("So luong phai lon hon 0");
            }
            if (product.getStock() < qty) {
                throw new BadRequestException(
                        "San pham '" + product.getName() + "' khong du hang (con " + product.getStock() + " " + product.getUnit() + ")");
            }

            product.setStock(product.getStock() - qty);
            productRepository.save(product);

            order.addItem(new OrderItem(product, qty));
        }

        // Ap dung voucher: tinh giam gia tren tong truoc khi luu.
        // Dung lai dung duong kiem tra cua VoucherSuggestionService de man hinh
        // goi y va luc tao don khong the noi khac nhau. So tien giam luon do
        // server tinh tu du lieu trong DB, khong dung so client gui len.
        String voucherCode = request.voucherCode();
        double discount = 0;
        Voucher appliedVoucher = null;
        if (voucherCode != null && !voucherCode.isBlank()) {
            Optional<Voucher> found = voucherRepository.findByCodeIgnoreCase(voucherCode.trim());
            if (found.isPresent()) {
                Voucher voucher = found.get();
                String reason = voucherSuggestionService.reasonNotUsable(
                        voucher, request.customerId(), order.getTotalAmount(), paymentMethod);
                if (reason == null) {
                    // Giu luot nguyen tu: het luot thi claimOneUsage tra 0 va ma
                    // khong duoc ap dung, thay vi ghi de usedCount lam vuot luot.
                    if (voucherRepository.claimOneUsage(voucher.getId()) == 1) {
                        discount = voucher.discountFor(order.getTotalAmount());
                        order.setVoucherCode(voucher.getCode());
                        order.setDiscountAmount(discount);
                        appliedVoucher = voucher;
                    }
                }
            }
        }
        order.setTotalAmount(order.getTotalAmount() - discount);
        if (order.getTotalAmount() < 0) order.setTotalAmount(0.0);

        Order saved = orderRepository.save(order);

        // Geocode dia chi giao hang de trang theo doi ve duoc ban do. Chay SAU khi
        // don da luu: geocode la loi goi mang ra ngoai, co the cham vai giay, va
        // khong duoc giu transaction mo trong luc cho mang. That bai thi bo qua —
        // don van tao binh thuong, chi khong co diem giao tren ban do.
        try {
            // Dia chi khach nhap o buoc thanh toan phai duoc uu tien. Truoc day cho
            // nay luon ghi de bang customer.getAddress() nen khach doi dia chi nhan
            // hang van bi giao ve dia chi trong ho so, va ban do tinh duong toi mot
            // noi khac han voi noi khach vua nhap.
            String address = request.deliveryAddress();
            if (address == null || address.isBlank()) {
                address = customer.getAddress();
            }
            if (address != null && !address.isBlank()) {
                saved.setDeliveryAddress(address.trim());
                trackingService.tryGeocodeDelivery(saved, address);
                saved = orderRepository.save(saved);
            }
        } catch (Exception ignored) {
            // Cố ý nuốt: địa chỉ không geocode được không phải lỗi của việc đặt hàng.
        }

        // Ghi nhan luot dung voucher: phai sau khi don co id, vi cot order_id
        // khong cho phep null. Dong nay la co so de gioi han "moi nguoi N lan"
        // va de hoan luot khi huy don.
        if (appliedVoucher != null) {
            voucherUsageRepository.save(new VoucherUsage(
                    appliedVoucher.getId(), request.customerId(), saved.getId(),
                    appliedVoucher.getCode(), discount));
        }

        // Ghi moc trang thai ban dau
        addHistory(saved, Status.PENDING, "Đơn hàng được tạo", OrderStatusHistory.Actor.SYSTEM,
                customer.getName());

        return saved;
    }

    /**
     * Cap nhat trang thai don hang + hoan lai ton kho khi huy + ghi dong thoi gian.
     *
     * <p>Giữ nguyên chu ky cu de khong pha vo loi goi dang co (mac dinh la STAFF).
     */
    @Transactional
    public Order updateStatus(Long id, String status, String note) {
        return updateStatus(id, status, note, OrderStatusHistory.Actor.STAFF, null);
    }

    /**
     * Cap nhat trang thai don hang, ghi lai nguoi thuc hien.
     *
     * <p>Day la mot trong hai cua duy nhat de doi trang thai don (cua con lai la
     * {@code applyStatus} dung noi bo). Moi thay doi deu sinh mot dong
     * {@link OrderStatusHistory} nen dong thoi gian luon day du.
     */
    @Transactional
    public Order updateStatus(Long id, String status, String note,
                              OrderStatusHistory.Actor actor,
                              String actorName) {
        Order order = findById(id);
        Status newStatus;
        try {
            newStatus = Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Trang thai khong hop le: " + status);
        }
        return applyStatus(order, newStatus, note, actor, actorName);
    }

    /**
     * Doi trang thai mot don da load san va ghi lich su. Khong tu kiem tra quyen
     * (noi goi phai kiem tra), nhung TU dong hoan kho khi chuyen sang huy va tu
     * choi chuyen mot don da huy sang trang thai khac.
     *
     * <p>Rieng viec huy duoc uy quyen cho {@link OrderCancellationService}: huy
     * khong chi doi trang thai ma con hoan kho, hoan luot voucher va ghi nhan
     * hoan tien. Neu o day tu lam thi se co hai duong huy khac nhau, va duong nao
     * quen hoan voucher thi voucher bi tru oan.
     */
    @Transactional
    public Order applyStatus(Order order, Status newStatus, String note,
                             OrderStatusHistory.Actor actor,
                             String actorName) {
        if (newStatus == order.getStatus()) {
            return order;
        }

        // Don da huy la trang thai cuoi: khong the quay lai luong giao hang.
        if (order.getStatus() == Status.CANCELLED) {
            throw new ConflictException(
                    "Don hang da huy (" + order.getOrderCode() + ") nen khong the chuyen sang " + newStatus);
        }

        if (newStatus == Status.CANCELLED) {
            String reason = (note == null || note.isBlank()) ? "Nhân viên hủy đơn" : note.trim();
            return cancellationService.doCancel(order, reason, actor, actorName, false);
        }

        // Đường thủ công: nhân viên vẫn có thể đổi trạng thái bằng nút cũ. Không
        // đóng dấu mốc giờ ở đây thì đơn sang "Đang giao" mà không có
        // estimated_delivery_at, và vòng quét nền (chỉ tìm đơn CÓ mốc giờ) sẽ bỏ
        // qua nó vĩnh viễn — đơn nằm im ở "Đang giao" mãi mãi.
        stampDeliveryTimes(order, newStatus);

        order.setStatus(newStatus);
        Order saved = orderRepository.save(order);
        addHistory(saved, newStatus, note, actor, actorName);
        return saved;
    }

    /**
     * Ghi các mốc thời gian giao hàng khi trạng thái được đổi bằng đường thủ công.
     *
     * <p>Chỉ điền chỗ còn trống: mốc do {@link OrderDeliveryService} đã ghi lúc xác
     * nhận là mốc thật của chuyến đi, không được ghi đè. Nhờ vậy đơn đi qua đường
     * chính rồi bị đổi trạng thái thủ công vẫn giữ đúng giờ bắt đầu giao ban đầu.
     *
     * <p>ETA tính bằng {@link DeliveryEstimateService} — cùng công thức với đường
     * chính, nên hai đường không thể cho ra hai con số khác nhau cho cùng một đơn.
     * Không có estimate service (bài test dựng tay) hoặc không tính được thì dùng
     * mốc mặc định của cấu hình; đơn vẫn có giờ để vòng quét hoàn tất.
     */
    private void stampDeliveryTimes(Order order, Status newStatus) {
        LocalDateTime now = LocalDateTime.now();

        if (newStatus == Status.CONFIRMED || newStatus == Status.SHIPPING) {
            if (order.getConfirmedAt() == null) {
                order.setConfirmedAt(now);
            }
        }

        if (newStatus == Status.SHIPPING) {
            LocalDateTime start = order.getShippingStartedAt() != null
                    ? order.getShippingStartedAt() : now;
            order.setShippingStartedAt(start);

            if (order.getEstimatedDeliveryAt() == null) {
                int minutes = order.getEstimatedDeliveryMinutes() != null
                        ? order.getEstimatedDeliveryMinutes()
                        : resolveDeliveryMinutes(order);
                order.setEstimatedDeliveryAt(start.plusMinutes(minutes));
            }
        }

        if (newStatus == Status.DELIVERED && order.getDeliveredAt() == null) {
            order.setDeliveredAt(now);
        }
    }

    /**
     * Số phút giao dự kiến cho đơn đi đường thủ công.
     *
     * <p>Ghi kèm khoảng cách và nguồn ước tính nếu tính được, để màn hình chi tiết
     * có cùng bộ số với đơn đi đường chính. Không tính được thì dùng mốc mặc định —
     * đơn vẫn phải có giờ hẹn, nếu không vòng quét nền bỏ qua nó.
     */
    private int resolveDeliveryMinutes(Order order) {
        if (estimateService == null) {
            order.setEstimatedDeliveryMinutes(DEFAULT_DELIVERY_MINUTES);
            return DEFAULT_DELIVERY_MINUTES;
        }
        try {
            DeliveryEstimateService.Estimate estimate = estimateService.estimate(order);
            order.setDistanceKm(estimate.distanceKm());
            order.setEstimatedDeliveryMinutes(estimate.minutes());
            order.setEstimateSource(estimate.source().name());
            order.setWarehouseAddress(estimate.warehouseAddress());
            return estimate.minutes();
        } catch (Exception e) {
            // Dịch vụ dẫn đường trục trặc không được làm hỏng thao tác đổi trạng thái.
            log.warn("[Order] Khong tinh duoc ETA cho don {}: {}",
                    order.getOrderCode(), e.toString());
            order.setEstimatedDeliveryMinutes(DEFAULT_DELIVERY_MINUTES);
            return DEFAULT_DELIVERY_MINUTES;
        }
    }

    /** Mốc mặc định, khớp {@code delivery.fallback-minutes} của cấu hình. */
    private static final int DEFAULT_DELIVERY_MINUTES = 30;



    /**
     * Xoa don hang; neu don chua giao/cancellate thi hoan lai ton kho.
     */
    @Transactional
    public void delete(Long id) {
        Order order = findById(id);
        if (order.getStatus() != Status.CANCELLED && order.getStatus() != Status.DELIVERED) {
            restoreStock(order);
        }
        orderRepository.delete(order);
    }

    /** Ghi mot dong lich su trang thai (luon co nguoi thuc hien). */
    private void addHistory(Order order, Status status, String note,
                            OrderStatusHistory.Actor actor,
                            String actorName) {
        OrderStatusHistory h = new OrderStatusHistory(order, status, note, actor, actorName);
        historyRepository.save(h);
    }

    private void restoreStock(Order order) {
        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStock(product.getStock() + item.getQuantity());
            productRepository.save(product);
        }
    }

    public long countByStatus(Status status) {
        return orderRepository.countByStatus(status);
    }
}