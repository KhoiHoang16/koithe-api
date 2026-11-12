package com.milktea.promotion.dto;

import com.milktea.promotion.entity.LoaiGiamGia;
import java.math.BigDecimal;
import java.time.Instant;

public record ActiveInvoicePromotionResponse(
        Long id,
        Long maChuongTrinh,
        String tenChuongTrinh,
        String moTa,
        Instant ngayBatDau,
        Instant ngayKetThuc,
        BigDecimal donHangToiThieu,
        LoaiGiamGia loaiGiamGia,
        BigDecimal giaTriGiam,
        BigDecimal mucGiamToiDa
) {
}

