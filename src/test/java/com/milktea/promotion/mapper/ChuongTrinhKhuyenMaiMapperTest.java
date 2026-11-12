package com.milktea.promotion.mapper;

import static org.junit.jupiter.api.Assertions.*;

import com.milktea.promotion.dto.ChuongTrinhKhuyenMaiResponse;
import com.milktea.promotion.entity.ChuongTrinhKhuyenMai;
import com.milktea.promotion.enums.TrangThaiKhuyenMai;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class ChuongTrinhKhuyenMaiMapperTest {

    private final ChuongTrinhKhuyenMaiMapper mapper = Mappers.getMapper(ChuongTrinhKhuyenMaiMapper.class);

    @Test
    @DisplayName("dangHoatDong = false -> Trạng thái TAM_NGUNG")
    void testMapTrangThai_TamNgung() {
        ChuongTrinhKhuyenMai entity = new ChuongTrinhKhuyenMai();
        entity.setId(1L);
        entity.setTenChuongTrinh("Test");
        entity.setNgayBatDau(Instant.now().minus(1, ChronoUnit.DAYS));
        entity.setNgayKetThuc(Instant.now().plus(1, ChronoUnit.DAYS));
        entity.setDangHoatDong(false);

        ChuongTrinhKhuyenMaiResponse res = mapper.toResponse(entity);
        assertEquals(TrangThaiKhuyenMai.TAM_NGUNG, res.trangThai());
        assertFalse(res.dangHoatDong());
    }

    @Test
    @DisplayName("now < ngayBatDau -> Trạng thái SAP_DIEN_RA")
    void testMapTrangThai_SapDienRa() {
        ChuongTrinhKhuyenMai entity = new ChuongTrinhKhuyenMai();
        entity.setId(2L);
        entity.setTenChuongTrinh("Test Sắp diễn ra");
        entity.setNgayBatDau(Instant.now().plus(1, ChronoUnit.DAYS));
        entity.setNgayKetThuc(Instant.now().plus(5, ChronoUnit.DAYS));
        entity.setDangHoatDong(true);

        ChuongTrinhKhuyenMaiResponse res = mapper.toResponse(entity);
        assertEquals(TrangThaiKhuyenMai.SAP_DIEN_RA, res.trangThai());
        assertTrue(res.dangHoatDong());
    }

    @Test
    @DisplayName("now > ngayKetThuc -> Trạng thái HET_HAN")
    void testMapTrangThai_HetHan() {
        ChuongTrinhKhuyenMai entity = new ChuongTrinhKhuyenMai();
        entity.setId(3L);
        entity.setTenChuongTrinh("Test Hết hạn");
        entity.setNgayBatDau(Instant.now().minus(5, ChronoUnit.DAYS));
        entity.setNgayKetThuc(Instant.now().minus(1, ChronoUnit.DAYS));
        entity.setDangHoatDong(true);

        ChuongTrinhKhuyenMaiResponse res = mapper.toResponse(entity);
        assertEquals(TrangThaiKhuyenMai.HET_HAN, res.trangThai());
        assertTrue(res.dangHoatDong());
    }

    @Test
    @DisplayName("ngayBatDau <= now <= ngayKetThuc -> Trạng thái DANG_DIEN_RA")
    void testMapTrangThai_DangDienRa() {
        ChuongTrinhKhuyenMai entity = new ChuongTrinhKhuyenMai();
        entity.setId(4L);
        entity.setTenChuongTrinh("Test Đang diễn ra");
        entity.setNgayBatDau(Instant.now().minus(1, ChronoUnit.DAYS));
        entity.setNgayKetThuc(Instant.now().plus(1, ChronoUnit.DAYS));
        entity.setDangHoatDong(true);

        ChuongTrinhKhuyenMaiResponse res = mapper.toResponse(entity);
        assertEquals(TrangThaiKhuyenMai.DANG_DIEN_RA, res.trangThai());
        assertTrue(res.dangHoatDong());
    }
}

