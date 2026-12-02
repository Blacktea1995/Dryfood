package com.evomap.dryfood.repository;

import com.evomap.dryfood.model.VoucherUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VoucherUsageRepository extends JpaRepository<VoucherUsage, Long> {

    /** So lan mot nguoi da dung mot voucher (chi tinh luot con hieu luc). */
    long countByVoucherIdAndUserIdAndActiveTrue(Long voucherId, Long userId);

    /** Cac luot dung cua mot don, de hoan khi huy. */
    List<VoucherUsage> findByOrderIdAndActiveTrue(Long orderId);

    /** So lan mot nguoi da dung mot ma (theo ma, phong khi voucher bi tao lai). */
    @Query("SELECT COUNT(u) FROM VoucherUsage u WHERE u.code = :code AND u.userId = :userId AND u.active = true")
    long countActiveByCodeAndUser(@Param("code") String code, @Param("userId") Long userId);
}
