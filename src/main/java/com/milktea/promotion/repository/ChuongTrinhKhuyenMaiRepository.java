package com.milktea.promotion.repository;

import com.milktea.promotion.entity.ChuongTrinhKhuyenMai;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChuongTrinhKhuyenMaiRepository extends JpaRepository<ChuongTrinhKhuyenMai, Long> {
    Page<ChuongTrinhKhuyenMai> findByDeletedAtIsNull(Pageable pageable);

    Optional<ChuongTrinhKhuyenMai> findByIdAndDeletedAtIsNull(Long id);

    @Modifying
    @Query("UPDATE ChuongTrinhKhuyenMai c SET c.dangHoatDong = false WHERE c.ngayKetThuc < :now AND c.dangHoatDong = true AND c.deletedAt IS NULL")
    int deactivateExpiredPromotions(@Param("now") Instant now);
}
