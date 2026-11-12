package com.milktea.promotion.dto;

import com.milktea.promotion.enums.TrangThaiKhuyenMai;
import java.time.Instant;

public record ChuongTrinhKhuyenMaiResponse(
        Long id,
        String tenChuongTrinh,
        String moTa,
        Instant ngayBatDau,
        Instant ngayKetThuc,
        Boolean dangHoatDong,
        TrangThaiKhuyenMai trangThai) {
}
