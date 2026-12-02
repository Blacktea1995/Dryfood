package com.evomap.dryfood.repository;

import com.evomap.dryfood.model.Voucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    Optional<Voucher> findByCodeIgnoreCase(String code);

    List<Voucher> findAllByOrderByIdDesc();

    /**
     * Giu mot luot dung voucher theo kieu nguyen tu (atomic).
     *
     * <p>Vi sao khong doc roi ghi: hai nguoi cung bam dat hang o giay cuoi cung se
     * cung doc {@code usedCount = quantity - 1} roi cung ghi {@code quantity}, nen
     * voucher bi dung qua so luot phat hanh. Dieu kien {@code used_count < quantity}
     * nam ngay trong cau UPDATE nen co so du lieu tu choi lan ghi thu hai.
     *
     * @return 1 neu giu duoc luot, 0 neu da het luot (hoac khong ton tai)
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Voucher v SET v.usedCount = v.usedCount + 1 " +
           "WHERE v.id = :id AND (v.quantity IS NULL OR v.usedCount < v.quantity)")
    int claimOneUsage(@Param("id") Long id);

    /** Tra lai mot luot da giu, dung khi huy don. Khong de usedCount am. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Voucher v SET v.usedCount = v.usedCount - 1 " +
           "WHERE v.id = :id AND v.usedCount > 0")
    int releaseOneUsage(@Param("id") Long id);
}
