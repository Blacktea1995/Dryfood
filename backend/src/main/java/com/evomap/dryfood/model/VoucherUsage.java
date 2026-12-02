package com.evomap.dryfood.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Mot lan dung voucher, gan voi dung mot don hang.
 *
 * <p>Vi sao can bang rieng: {@code Voucher.usedCount} chi dem tong, khong biet
 * ai da dung. Muon gioi han "moi nguoi toi da N lan" va hoan luot khi huy don
 * thi phai luu tung lan dung.
 *
 * <p>Xoa don se khong xoa dong nay (khong khai bao cascade): day la vet doi soat,
 * mat no thi khong biet luot da bi tru thuoc ve ai.
 */
@Entity
@Table(
        name = "voucher_usages",
        indexes = {
                @Index(name = "idx_voucher_usage_voucher_user", columnList = "voucher_id,user_id"),
                @Index(name = "idx_voucher_usage_order", columnList = "order_id")
        }
)
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class VoucherUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Ma da dung. Giu id thay vi doi tuong de khong keo lazy theo khi doc lich su. */
    @Column(name = "voucher_id", nullable = false)
    private Long voucherId;

    /** Tai khoan da dung (null neu don khong gan voi tai khoan nao). */
    @Column(name = "user_id")
    private Long userId;

    /** Don da dung ma nay. */
    @Column(name = "order_id", nullable = false)
    private Long orderId;

    /** Ma voucher tai thoi diem dung, de doc lich su khong can join. */
    @Column(nullable = false, length = 40)
    private String code;

    /** So tien da duoc giam cho don nay. */
    @Column(nullable = false)
    private Double discountAmount = 0.0;

    /**
     * Luot nay con hieu luc hay da hoan.
     *
     * <p>Huy don thi dat ve false va tru lai {@code Voucher.usedCount}, thay vi
     * xoa dong. Giu lai de biet mot nguoi da tung dung ma hay chua.
     */
    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false)
    private LocalDateTime usedAt = LocalDateTime.now();

    /** Thoi diem hoan luot (null neu chua hoan). */
    private LocalDateTime releasedAt;

    public VoucherUsage() {
    }

    public VoucherUsage(Long voucherId, Long userId, Long orderId, String code, Double discountAmount) {
        this.voucherId = voucherId;
        this.userId = userId;
        this.orderId = orderId;
        this.code = code;
        this.discountAmount = discountAmount;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVoucherId() {
        return voucherId;
    }

    public void setVoucherId(Long voucherId) {
        this.voucherId = voucherId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public Double getDiscountAmount() {
        return discountAmount;
    }

    public void setDiscountAmount(Double discountAmount) {
        this.discountAmount = discountAmount;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDateTime getUsedAt() {
        return usedAt;
    }

    public void setUsedAt(LocalDateTime usedAt) {
        this.usedAt = usedAt;
    }

    public LocalDateTime getReleasedAt() {
        return releasedAt;
    }

    public void setReleasedAt(LocalDateTime releasedAt) {
        this.releasedAt = releasedAt;
    }
}
