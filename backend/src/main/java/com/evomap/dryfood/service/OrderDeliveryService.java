package com.evomap.dryfood.service;

import com.evomap.dryfood.exception.ConflictException;
import com.evomap.dryfood.exception.NotFoundException;
import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.OrderStatusHistory;
import com.evomap.dryfood.repository.OrderRepository;
import com.evomap.dryfood.repository.OrderStatusHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Luồng giao hàng mô phỏng: xác nhận đơn → tự chuyển "Đang giao" → tự chuyển
 * "Đã giao" khi tới giờ.
 *
 * <h2>Vì sao trạng thái đi qua hai bước trong cùng một giao dịch</h2>
 * <p>Yêu cầu nói rõ: sau khi nhân viên bấm "XÁC NHẬN ĐƠN HÀNG", đơn phải chuyển
 * ngay sang "Đang giao" và <b>không</b> cần ai bấm thêm bước nào. Nhưng dòng thời
 * gian của khách vẫn phải kể đủ hai mốc "Đã xác nhận" và "Đang giao", mỗi mốc có
 * giờ riêng.
 *
 * <p>Cách làm: ghi hai dòng lịch sử (CONFIRMED rồi SHIPPING) và để trạng thái cuối
 * cùng của đơn là SHIPPING. Hai mốc thời gian {@code confirmedAt} và
 * {@code shippingStartedAt} được lưu riêng nên giao diện hiển thị được cả hai, dù
 * trạng thái trong DB chỉ là một giá trị.
 *
 * <h2>Vì sao bước hoàn tất nằm ở tiến trình nền chứ không ở đây</h2>
 * <p>Đơn giao xong sau vài chục phút, không phải ngay lúc bấm. Không thể giữ một
 * luồng ngủ chờ trong giao dịch HTTP. Vì vậy mốc phải chuyển đơn được <b>lưu vào
 * DB</b> ({@code estimated_delivery_at}), và {@link DeliveryCompletionTask} đọc
 * lại mốc đó để chuyển trạng thái. Nhờ vậy tiến trình chết hay khởi động lại vẫn
 * không mất đơn nào.
 */
@Service
public class OrderDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(OrderDeliveryService.class);

    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final DeliveryEstimateService estimateService;

    public OrderDeliveryService(OrderRepository orderRepository,
                                OrderStatusHistoryRepository historyRepository,
                                DeliveryEstimateService estimateService) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.estimateService = estimateService;
    }

    /**
     * Nhân viên xác nhận đơn: tính khoảng cách/ETA, chuyển thẳng sang "Đang giao"
     * và hẹn giờ tự hoàn tất.
     *
     * <p>Chống xác nhận trùng ở hai lớp:
     * <ol>
     *   <li>Kiểm tra {@code status == PENDING} trước khi làm gì, trả về 409 kèm
     *       trạng thái hiện tại.</li>
     *   <li>{@code @Version} trên {@code Order} khiến hai yêu cầu đồng thời không
     *       cùng ghi được: yêu cầu thứ hai nhận lỗi lạc hậu phiên bản và bị từ
     *       chối, thay vì ghi đè mốc giờ của yêu cầu thứ nhất.</li>
     * </ol>
     *
     * @param orderId   đơn cần xác nhận
     * @param adminName tên nhân viên bấm nút (ghi vào lịch sử)
     * @return đơn đã ở trạng thái SHIPPING
     * @throws NotFoundException đơn không tồn tại
     * @throws ConflictException đơn không còn ở trạng thái chờ xác nhận
     */
    @Transactional
    public Order confirm(Long orderId, String adminName) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy đơn hàng id=" + orderId));

        if (order.getStatus() != Order.Status.PENDING) {
            throw new ConflictException(
                    "Đơn " + order.getOrderCode() + " đang ở trạng thái \"" + statusLabel(order.getStatus())
                            + "\" nên không xác nhận được nữa.");
        }

        LocalDateTime now = LocalDateTime.now();

        // Tính trước khi ghi: nếu dịch vụ dẫn đường chậm, đơn chưa bị sửa dở dang.
        DeliveryEstimateService.Estimate estimate = estimateService.estimate(order);

        // Mốc 1: đã xác nhận.
        order.setConfirmedAt(now);
        order.setWarehouseAddress(estimate.warehouseAddress());
        order.setDistanceKm(estimate.distanceKm());
        order.setEstimatedDeliveryMinutes(estimate.minutes());
        order.setEstimateSource(estimate.source().name());
        historyRepository.save(new OrderStatusHistory(
                order, Order.Status.PENDING, Order.Status.CONFIRMED,
                "Nhân viên xác nhận đơn hàng.",
                OrderStatusHistory.Actor.STAFF, adminName));

        // Mốc 2: bắt đầu giao ngay, không cần thao tác thủ công.
        LocalDateTime startedAt = now;
        LocalDateTime eta = estimateService.estimatedArrival(startedAt, estimate.minutes());
        order.setStatus(Order.Status.SHIPPING);
        order.setShippingStartedAt(startedAt);
        order.setEstimatedDeliveryAt(eta);

        String estimateNote = estimate.distanceKm() == null
                ? "Bắt đầu giao hàng. Chưa xác định được khoảng cách nên thời gian giao dự kiến là "
                        + estimate.minutes() + " phút."
                : "Bắt đầu giao hàng. Khoảng cách " + fmtKm(estimate.distanceKm())
                        + " km, dự kiến giao sau " + estimate.minutes() + " phút.";
        historyRepository.save(new OrderStatusHistory(
                order, Order.Status.CONFIRMED, Order.Status.SHIPPING,
                estimateNote,
                OrderStatusHistory.Actor.STAFF, adminName));

        Order saved = orderRepository.save(order);
        log.info("[Delivery] Don {} da xac nhan va bat dau giao, hen gio {} ({} phut, nguon {})",
                saved.getOrderCode(), eta, estimate.minutes(), estimate.source());
        return saved;
    }

    /**
     * Chuyển một đơn đã tới hạn sang "Đã giao".
     *
     * <p>Chạy trong giao dịch riêng cho từng đơn: một đơn lỗi không được làm cả
     * vòng quét dừng lại. Câu UPDATE có điều kiện trạng thái đảm bảo chỉ đúng một
     * lần đổi thành công, và chỉ khi đó mới ghi dòng lịch sử.
     *
     * @return true nếu lần gọi này thực sự đổi trạng thái đơn
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean completeOne(Long orderId, String note) {
        LocalDateTime now = LocalDateTime.now();
        int changed = orderRepository.markDeliveredIfShipping(orderId, now);
        if (changed != 1) {
            // Đơn đã được chuyển trước đó (vòng quét khác, hoặc nhân viên). Không
            // ghi lịch sử: sẽ thành dòng mồ côi nói về một lần đổi không xảy ra.
            return false;
        }
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            return false;
        }
        historyRepository.save(new OrderStatusHistory(
                order, Order.Status.SHIPPING, Order.Status.DELIVERED,
                note, OrderStatusHistory.Actor.SYSTEM, "Hệ thống giao hàng"));
        return true;
    }

    /**
     * Quét các đơn đã tới hạn và hoàn tất chúng.
     *
     * <p>Bọc mỗi đơn trong try/catch: một đơn có dữ liệu hỏng không được làm những
     * đơn còn lại không bao giờ được giao.
     *
     * @return số đơn đã chuyển sang "Đã giao" trong lần chạy này
     */
    @Transactional
    public int completeDue() {
        List<Order> due = orderRepository.findDueForDelivery(LocalDateTime.now());
        int completed = 0;
        for (Order order : due) {
            try {
                if (completeOne(order.getId(),
                        "Hệ thống tự động chuyển sang Đã giao theo thời gian giao dự kiến.")) {
                    completed++;
                }
            } catch (Exception e) {
                log.warn("[Delivery] Khong hoan tat duoc don id={}: {}", order.getId(), e.toString());
            }
        }
        return completed;
    }

    /**
     * Vá mốc giờ cho các đơn đang giao nhưng thiếu {@code estimated_delivery_at}.
     *
     * <p>Đây là dữ liệu có trước chức năng này. Không vá thì những đơn đó nằm im ở
     * "Đang giao" mãi mãi, vì vòng quét chỉ tìm đơn có mốc giờ.
     *
     * @return số đơn đã được vá
     */
    @Transactional
    public int backfillShippingEta() {
        List<Order> stale = orderRepository.findShippingWithoutEta();
        int patched = 0;
        for (Order order : stale) {
            try {
                // Lấy mốc bắt đầu giao nếu có, không thì lấy lúc xác nhận, không thì
                // lúc tạo đơn — luôn là một mốc thật đã có trong dữ liệu.
                LocalDateTime start = order.getShippingStartedAt() != null
                        ? order.getShippingStartedAt()
                        : order.getConfirmedAt() != null ? order.getConfirmedAt() : order.getCreatedAt();
                DeliveryEstimateService.Estimate estimate = estimateService.estimate(order);
                order.setShippingStartedAt(start);
                order.setEstimatedDeliveryMinutes(estimate.minutes());
                order.setEstimatedDeliveryAt(estimateService.estimatedArrival(start, estimate.minutes()));
                order.setEstimateSource(estimate.source().name());
                if (order.getDistanceKm() == null) {
                    order.setDistanceKm(estimate.distanceKm());
                }
                if (order.getWarehouseAddress() == null) {
                    order.setWarehouseAddress(estimate.warehouseAddress());
                }
                orderRepository.save(order);
                patched++;
            } catch (Exception e) {
                log.warn("[Delivery] Khong va duoc moc gio cho don id={}: {}", order.getId(), e.toString());
            }
        }
        if (patched > 0) {
            log.info("[Delivery] Da va moc gio giao cho {} don cu dang o trang thai Dang giao", patched);
        }
        return patched;
    }

    /**
     * Bản dịch trạng thái để câu lỗi đọc được với người dùng.
     *
     * <p>Không dùng chung lớp nhãn của giao diện: thông báo lỗi là văn bản phía
     * server, phải tự đứng được một mình.
     */
    public static String statusLabel(Order.Status status) {
        if (status == null) {
            return "Không xác định";
        }
        return switch (status) {
            case PENDING -> "Chờ xác nhận";
            case CONFIRMED -> "Đã xác nhận";
            case SHIPPING -> "Đang giao";
            case DELIVERED -> "Đã giao";
            case CANCELLED -> "Đã hủy";
        };
    }

    private static String fmtKm(double km) {
        return String.format(java.util.Locale.US, "%.1f", km);
    }
}
