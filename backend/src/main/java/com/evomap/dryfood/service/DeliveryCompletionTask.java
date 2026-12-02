package com.evomap.dryfood.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tiến trình nền tự chuyển đơn "Đang giao" sang "Đã giao" khi tới giờ hẹn.
 *
 * <h2>Vì sao đây là tiến trình nền, không phải việc của trình duyệt</h2>
 * <p>Mốc giờ hoàn tất đã được lưu trong DB ngay lúc nhân viên xác nhận đơn. Tiến
 * trình này chỉ đọc lại mốc đó và cập nhật trạng thái — nghĩa là:
 * <ul>
 *   <li>Khách đóng trình duyệt, tắt máy, hay chưa từng mở trang theo dõi: đơn vẫn
 *       được chuyển đúng giờ.</li>
 *   <li>Máy chủ khởi động lại: sau khi lên, vòng quét đầu tiên thấy các đơn đã
 *       quá hạn và chuyển chúng ngay. Không mất đơn nào.</li>
 *   <li>Chạy hai lần liên tiếp: câu UPDATE có điều kiện {@code status = SHIPPING}
 *       nên lần thứ hai không đổi được dòng nào và không ghi thêm lịch sử.</li>
 * </ul>
 *
 * <h2>Cấu hình</h2>
 * <pre>
 *   delivery.scheduler.enabled  = true    # bật/tắt tiến trình
 *   delivery.scheduler.sweep-ms = 30000   # bao lâu quét một lần (ms)
 * </pre>
 *
 * <p>Mặc định <b>bật</b>: đây là chức năng nghiệp vụ đã được yêu cầu, không phải
 * tuỳ chọn phụ. Đặt {@code delivery.scheduler.enabled=false} để tắt khi cần.
 */
@Component
public class DeliveryCompletionTask {

    private static final Logger log = LoggerFactory.getLogger(DeliveryCompletionTask.class);

    private final OrderDeliveryService deliveryService;
    private final DeliveryEstimateService estimateService;
    private final boolean enabled;

    public DeliveryCompletionTask(OrderDeliveryService deliveryService,
                                  DeliveryEstimateService estimateService,
                                  @Value("${delivery.scheduler.enabled:true}") boolean enabled) {
        this.deliveryService = deliveryService;
        this.estimateService = estimateService;
        this.enabled = enabled;
    }

    /**
     * Quét đơn tới hạn.
     *
     * <p>{@code fixedDelay} chứ không phải {@code fixedRate}: nếu một lượt quét
     * chậm (nhiều đơn, dịch vụ ngoài treo) thì lượt sau phải chờ, không chồng lên
     * nhau. Thời gian khởi động chờ 10 giây để ứng dụng lên xong đã.
     */
    /**
     * Chay mot lan ngay sau khi ung dung khoi dong xong.
     *
     * <p>Hai viec, theo dung thu tu:
     * <ol>
     *   <li><b>Va moc gio</b> cho cac don dang "Dang giao" nhung chua co
     *       {@code estimated_delivery_at}. Day la du lieu co truoc chuc nang nay;
     *       khong va thi chung nam im o "Dang giao" mai mai vi vong quet chi tim
     *       don co moc gio.</li>
     *   <li><b>Quet ngay mot vong</b>: may chu vua bat lai sau khi tat vai tieng
     *       thi da co don qua han tu lau, khong the doi 30 giay nua moi xu ly.</li>
     * </ol>
     *
     * <p>Dung {@code ApplicationReadyEvent} chu khong phai {@code @PostConstruct}:
     * luc do Hibernate va toan bo repository da san sang, va {@code ddl-auto=update}
     * da tao xong cac cot moi.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (!enabled) {
            return;
        }
        try {
            int patched = deliveryService.backfillShippingEta();
            if (patched > 0) {
                log.warn("[Delivery] Da va moc gio giao cho {} don cu dang o trang thai Dang giao",
                        patched);
            }
        } catch (Exception e) {
            log.error("[Delivery] Khong va duoc moc gio giao cho don cu: {}", e.toString(), e);
        }
        // Geocode san toa do kho trong nang. Lam o day, khong phai trong luot xem
        // dau tien cua khach: Nominatim co the mat vai chuc giay, va neu de no roi
        // vao duong nguoi dung thi ban do trong tron luc cho.
        try {
            estimateService.warmUpWarehouse();
        } catch (Exception e) {
            log.warn("[Delivery] Khong ham nong duoc toa do kho: {}", e.toString());
        }
        completeDueDeliveries();
    }

    @Scheduled(fixedDelayString = "${delivery.scheduler.sweep-ms:30000}", initialDelay = 10_000)
    public void completeDueDeliveries() {
        if (!enabled) {
            return;
        }
        try {
            int completed = deliveryService.completeDue();
            if (completed > 0) {
                log.info("[Delivery] Tu dong chuyen {} don sang Da giao", completed);
            }
        } catch (Exception e) {
            // Không để ngoại lệ thoát ra khỏi tác vụ định kỳ: Spring sẽ ghi log
            // nhưng lần chạy sau vẫn phải tiếp tục.
            log.error("[Delivery] Vong quet giao hang loi: {}", e.toString(), e);
        }
    }
}
