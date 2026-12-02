package com.evomap.dryfood.repository;

import com.evomap.dryfood.model.Order;
import com.evomap.dryfood.model.Order.PaymentMethod;
import com.evomap.dryfood.model.Order.PaymentStatus;
import com.evomap.dryfood.model.Order.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderCodeIgnoreCase(String orderCode);

    List<Order> findByStatusOrderByCreatedAtDesc(Status status);

    /** Lay toan bo don hang + items + customer trong 1-2 query (tranh N+1 lazy khi serialize/xu ly). */
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items LEFT JOIN FETCH o.customer ORDER BY o.createdAt DESC")
    List<Order> findAllWithItems();

    /** Lay don theo trang thai + items + customer (1-2 query). */
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items LEFT JOIN FETCH o.customer WHERE o.status = :status ORDER BY o.createdAt DESC")
    List<Order> findByStatusWithItems(@Param("status") Status status);

    /** Phan trang: chi lay id cac don cua 1 trang (LIMIT nhanh tren bang orders). */
    @Query(value = "SELECT o.id FROM orders o ORDER BY o.created_at DESC LIMIT :limit OFFSET :offset", nativeQuery = true)
    List<Long> findPageIds(@Param("limit") int limit, @Param("offset") int offset);

    /** Phan trang + loc trang thai: id cac don cua 1 trang. */
    @Query(value = "SELECT o.id FROM orders o WHERE o.status = :status ORDER BY o.created_at DESC LIMIT :limit OFFSET :offset", nativeQuery = true)
    List<Long> findPageIdsByStatus(@Param("status") String status,
                                   @Param("limit") int limit, @Param("offset") int offset);

    /** Lay don hang theo danh sach id, eager-fetch items + customer (2 buoc phan trang). */
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items LEFT JOIN FETCH o.customer WHERE o.id IN :ids ORDER BY o.createdAt DESC")
    List<Order> findByIdsWithItems(@Param("ids") List<Long> ids);

    /** Dem tong so don (cho phan trang). */
    long countByStatus(Status status);

    /** Lay don cua mot khach + items (1-2 query). */
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.customer.id = :customerId ORDER BY o.createdAt DESC")
    List<Order> findByCustomerIdWithItems(@Param("customerId") Long customerId);

    List<Order> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<Order> findByCustomerIdAndStatusOrderByCreatedAtDesc(Long customerId, Status status);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status <> :excluded AND o.createdAt BETWEEN :from AND :to")
    double sumTotalByStatusNotAndCreatedAtBetween(@Param("excluded") Status excluded,
                                                  @Param("from") LocalDateTime from,
                                                  @Param("to") LocalDateTime to);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status <> :excluded AND o.createdAt >= :from")
    double sumTotalByStatusNotAndCreatedAtAfter(@Param("excluded") Status excluded,
                                                @Param("from") LocalDateTime from);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status = :status")
    double sumTotalByStatus(@Param("status") Status status);

    /** Doanh thu + so don theo ngay (GROUP BY DATE), gioi han N ngay gan nhat. */
    @Query(value = "SELECT DATE(o.created_at), SUM(o.total_amount), COUNT(o.id) FROM orders o " +
            "WHERE o.status <> :excluded AND o.created_at >= :from " +
            "GROUP BY DATE(o.created_at) ORDER BY DATE(o.created_at) DESC LIMIT :limit", nativeQuery = true)
    List<Object[]> revenueByDay(@Param("from") LocalDateTime from,
                                @Param("excluded") String excluded,
                                @Param("limit") int limit);

    /** Doanh thu theo danh muc (GROUP BY category). */
    @Query("SELECT p.category, SUM(oi.price * oi.quantity) FROM OrderItem oi " +
            "JOIN oi.product p WHERE oi.order.status <> :excluded AND p.category IS NOT NULL " +
            "GROUP BY p.category")
    List<Object[]> revenueByCategory(@Param("excluded") Status excluded);

    /** Dem so don theo tung trang thai. */
    /**
     * So don da hoan tat (DELIVERED) cua mot khach. Dung de phan hang tai khoan.
     *
     * <p>Chi tinh DELIVERED: don dang giao chua chac thanh cong, don huy khong
     * duoc tinh (yeu cau nghiep vu).
     */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.customer.id = :customerId AND o.status = com.evomap.dryfood.model.Order$Status.DELIVERED")
    long countCompletedByCustomer(@Param("customerId") Long customerId);

    /** So don hoan tat cua khach trong khoang thoi gian (tinh nguong VIP theo so don). */
    @Query("SELECT COUNT(o) FROM Order o WHERE o.customer.id = :customerId " +
           "AND o.status = com.evomap.dryfood.model.Order$Status.DELIVERED AND o.createdAt >= :from")
    long countCompletedSince(@Param("customerId") Long customerId, @Param("from") LocalDateTime from);

    /** Tong chi tieu cua khach tren cac don hoan tat trong khoang thoi gian (tinh nguong VIP). */
    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.customer.id = :customerId " +
           "AND o.status = com.evomap.dryfood.model.Order$Status.DELIVERED AND o.createdAt >= :from")
    double sumCompletedSince(@Param("customerId") Long customerId, @Param("from") LocalDateTime from);

    @Query("SELECT o.status, COUNT(o) FROM Order o GROUP BY o.status")
    List<Object[]> countByStatusAll();

    /**
     * Don chuyen khoan chua thanh toan da qua han, de tac vu dinh ky tu huy.
     *
     * <p>Chi lay don con o trang thai chua giao (PENDING/CONFIRMED) va chua thu
     * duoc tien: don da chuyen sang dang giao thi khong duoc tu huy nua.
     *
     * @param methods cac phuong thuc chuyen khoan can xet
     * @param statuses trang thai don con huy duoc
     * @param before don tao truoc moc nay la qua han
     */
    @Query("SELECT o FROM Order o WHERE o.paymentMethod IN :methods "
            + "AND o.status IN :statuses "
            + "AND (o.paymentStatus IS NULL OR o.paymentStatus <> :paid) "
            + "AND o.createdAt < :before")
    List<Order> findExpiredUnpaidTransfers(@Param("methods") List<PaymentMethod> methods,
                                           @Param("statuses") List<Status> statuses,
                                           @Param("paid") PaymentStatus paid,
                                           @Param("before") LocalDateTime before);

    /**
     * Loc don theo trang thai thanh toan cho trang quan ly don.
     *
     * <p>Nhan chuoi va doi sang enum trong service de tra 400 ro rang khi gia tri
     * sai, thay vi loi 500 cua tang du lieu.
     */
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items LEFT JOIN FETCH o.customer "
            + "WHERE o.paymentStatus = :paymentStatus ORDER BY o.createdAt DESC")
    List<Order> findByPaymentStatusWithItems(@Param("paymentStatus") PaymentStatus paymentStatus);

    /** Don dang cho doi soat chuyen khoan (nhan vien can thay truoc tien). */
    @Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items LEFT JOIN FETCH o.customer "
            + "WHERE o.paymentStatus = :paymentStatus ORDER BY o.createdAt ASC")
    List<Order> findByPaymentStatusWithItemsOldestFirst(@Param("paymentStatus") PaymentStatus paymentStatus);

    /**
     * Top san pham ban chay: gop quantity + doanh thu theo product tu order_items
     * (bo don CANCELLED), 1 query GROUP BY thay vi load toan bo order vao memory
     * (truoc day 1000 don = 1000+ query lazy items -> treo tren cloud, HTTP 502).
     * Tra ve cac dong [productId, tongSoLuong, tongDoanhThu].
     */
    @Query("SELECT oi.product.id, SUM(oi.quantity), SUM(oi.price * oi.quantity) " +
           "FROM OrderItem oi WHERE oi.order.status <> :excluded " +
           "GROUP BY oi.product.id ORDER BY SUM(oi.quantity) DESC")
    List<Object[]> topProductsBySold(@Param("excluded") Status excluded);

    // ===== Giao hang mo phong: xu ly nen va cuu du lieu cu =====

    /**
     * Don dang giao va da toi han giao, de tien trinh nen chuyen sang DELIVERED.
     *
     * <p>Dieu kien {@code status = SHIPPING} nam ngay trong truy van: neu mot vong
     * quet khac (hoac nhan vien) da chuyen don truoc do thi don nay khong con trong
     * ket qua, nen khong co lan cap nhat thu hai.
     *
     * <p>Don co {@code estimatedDeliveryAt} null khong duoc lay: khong co moc gio thi
     * khong co gi de toi han. Nhung don do duoc va rieng luc khoi dong.
     */
    @Query("SELECT o FROM Order o WHERE o.status = com.evomap.dryfood.model.Order$Status.SHIPPING "
            + "AND o.estimatedDeliveryAt IS NOT NULL AND o.estimatedDeliveryAt <= :now "
            + "ORDER BY o.estimatedDeliveryAt ASC")
    List<Order> findDueForDelivery(@Param("now") LocalDateTime now);

    /**
     * Don dang giao nhung thieu moc gio giao (du lieu cu truoc khi co chuc nang).
     *
     * <p>Can va, neu khong thi cac don nay nam im o "Dang giao" vinh vien vi khong
     * bao gio toi han.
     */
    @Query("SELECT o FROM Order o WHERE o.status = com.evomap.dryfood.model.Order$Status.SHIPPING "
            + "AND o.estimatedDeliveryAt IS NULL")
    List<Order> findShippingWithoutEta();

    /**
     * Chuyen don sang DELIVERED chi khi no van dang SHIPPING.
     *
     * <p>Day la chot chong cap nhat trung: cau UPDATE tu kiem tra trang thai trong
     * cung mot cau lenh, nen hai tien trinh chay song song thi dung mot cau tra ve
     * 1 dong. So dong tra ve la can cu de quyet dinh co ghi lich su hay khong —
     * ghi lich su truoc roi moi update se tao dong mo coi.
     *
     * @return 1 neu lan goi nay thuc su doi trang thai, 0 neu don da doi roi
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Order o SET o.status = com.evomap.dryfood.model.Order$Status.DELIVERED, "
            + "o.deliveredAt = :now "
            + "WHERE o.id = :id AND o.status = com.evomap.dryfood.model.Order$Status.SHIPPING")
    int markDeliveredIfShipping(@Param("id") Long id, @Param("now") LocalDateTime now);
}
