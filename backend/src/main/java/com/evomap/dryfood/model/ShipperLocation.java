package com.evomap.dryfood.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Vi tri moi nhat cua nguoi giao hang cho mot don.
 *
 * <p>Mot don chi co toi da mot dong: vi tri cu bi ghi de. Ly do khong luu ca lich
 * su di chuyen: khach chi can biet "shipper dang o dau", con ve lai toan bo duong
 * di chi lam nang du lieu ma khong them thong tin huu ich tren ban do nho.
 *
 * <p>Gia tri nay do nguoi giao hang gui len, nen no la DU LIEU DO NGUOI KHAC KHAI
 * BAO, khong phai GPS doc tu thiet bi. Vi vay khong duoc dung vao bat ky quyet dinh
 * nao ve tien hay trang thai don.
 */
@Entity
@Table(name = "shipper_locations",
        uniqueConstraints = @UniqueConstraint(name = "uk_shipper_location_order", columnNames = "order_id"))
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class ShipperLocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(nullable = false)
    private Double lat;

    @Column(nullable = false)
    private Double lng;

    /** Ten nguoi giao, de khach biet ai dang cam hang. Null = khong ro. */
    @Column(name = "shipper_name", length = 120)
    private String shipperName;

    /** So dien thoai lien he. Null = khong hien. */
    @Column(name = "shipper_phone", length = 40)
    private String shipperPhone;

    /** Lan cuoi vi tri duoc cap nhat. Dung de canh bao "vi tri da cu". */
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected ShipperLocation() {
    }

    public ShipperLocation(Order order, Double lat, Double lng) {
        this.order = order;
        this.lat = lat;
        this.lng = lng;
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public void setOrder(Order order) {
        this.order = order;
    }

    public Double getLat() {
        return lat;
    }

    public void setLat(Double lat) {
        this.lat = lat;
    }

    public Double getLng() {
        return lng;
    }

    public void setLng(Double lng) {
        this.lng = lng;
    }

    public String getShipperName() {
        return shipperName;
    }

    public void setShipperName(String shipperName) {
        this.shipperName = shipperName;
    }

    public String getShipperPhone() {
        return shipperPhone;
    }

    public void setShipperPhone(String shipperPhone) {
        this.shipperPhone = shipperPhone;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
