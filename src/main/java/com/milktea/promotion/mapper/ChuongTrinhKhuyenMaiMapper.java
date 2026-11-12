package com.milktea.promotion.mapper;

import com.milktea.promotion.dto.ChuongTrinhKhuyenMaiRequest;
import com.milktea.promotion.dto.ChuongTrinhKhuyenMaiResponse;
import com.milktea.promotion.entity.ChuongTrinhKhuyenMai;
import com.milktea.promotion.enums.TrangThaiKhuyenMai;
import java.time.Instant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;

@Mapper(componentModel = "spring")
public interface ChuongTrinhKhuyenMaiMapper {

    @Mapping(target = "trangThai", source = "e", qualifiedByName = "mapTrangThai")
    ChuongTrinhKhuyenMaiResponse toResponse(ChuongTrinhKhuyenMai e);

    @Named("mapTrangThai")
    default TrangThaiKhuyenMai mapTrangThai(ChuongTrinhKhuyenMai e) {
        if (e == null) {
            return null;
        }
        Instant now = Instant.now();
        if (e.getNgayKetThuc() != null && now.isAfter(e.getNgayKetThuc())) {
            return TrangThaiKhuyenMai.HET_HAN;
        }
        if (Boolean.FALSE.equals(e.getDangHoatDong())) {
            return TrangThaiKhuyenMai.TAM_NGUNG;
        }
        if (e.getNgayBatDau() != null && now.isBefore(e.getNgayBatDau())) {
            return TrangThaiKhuyenMai.SAP_DIEN_RA;
        }
        return TrangThaiKhuyenMai.DANG_DIEN_RA;
    }

    @Mapping(target = "id", ignore = true)
    ChuongTrinhKhuyenMai toEntity(ChuongTrinhKhuyenMaiRequest r);

    @Mapping(target = "id", ignore = true)
    void updateEntity(@MappingTarget ChuongTrinhKhuyenMai entity, ChuongTrinhKhuyenMaiRequest r);
}
