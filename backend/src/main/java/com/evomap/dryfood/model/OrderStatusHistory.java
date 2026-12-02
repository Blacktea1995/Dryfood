package com.evomap.dryfood.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Moc trong dong thoi gian cua don hang: ghi lai moi lan cap nhat trang thai
 * (dat hang, xac nhan, dang giao, hoan tat, huy, xac nhan thanh toan) kem thoi
 * gian, nguoi thuc hien va ghi chu.
 *
 * <p>Day la nguon du lieu duy nhat cho dong thoi gian o trang theo doi don, nen
 * moi thay doi trang thai trong he thong deu phai di qua
 * {@code OrderService.applyStatus(...)} de ghi mot dong tai day.
 *
 * <p>Cac truong {@code actorType}/{@code actorName} duoc them sau: dong lich su
 * cu (tao truoc khi co hai truong nay) se de null va duoc hien thi la
 * "Hệ thống" — khong lam hong don cu.
 */
@Entity
@Table(name = "order_status_history")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class OrderStatusHistory {

    /** Ai la nguoi thuc hien thay doi trang thai. */
    public enum Actor {
        /** Khach hang tu thao tac (vi du tu huy don). */
        CUSTOMER,
        /** Nhan vien / quan tri thao tac trong trang quan ly don. */
        STAFF,
        /** Don vi van chuyen cap nhat (chua co vai tro nay trong he thong). */
        SHIPPER,
        /** He thong tu dong (tao don, tac vu dinh ky, doi soat tu dong). */
        SYSTEM
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Order.Status status;

    @Column(length = 500)
    private String note;

    /** Loai nguoi thuc hien. Null voi dong lich su cu. */
    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", length = 20)
    private Actor actorType;

    /** Ten hien thi cua nguoi thuc hien (khong luu email de tranh lo du lieu). */
    @Column(name = "actor_name", length = 120)
    private String actorName;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public OrderStatusHistory() {
    }

    public OrderStatusHistory(Order order, Order.Status status, String note) {
        this(order, status, note, Actor.SYSTEM, null);
    }

    public OrderStatusHistory(Order order, Order.Status status, String note, Actor actorType, String actorName) {
        this.order = order;
        this.status = status;
        this.note = note;
        this.actorType = actorType;
        this.actorName = actorName;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Don hang cua dong lich su. An khoi JSON: client da biet don dang xem, va
     * serialize nguoc lai se keo theo toan bo don + items (vong lap, payload lon).
     */
    @JsonIgnore
    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public Order.Status getStatus() {
        return status;
    }

    public void setStatus(Order.Status status) {
        this.status = status;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Actor getActorType() {
        return actorType;
    }

    public void setActorType(Actor actorType) {
        this.actorType = actorType;
    }

    public String getActorName() {
        return actorName;
    }

    public void setActorName(String actorName) {
        this.actorName = actorName;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
