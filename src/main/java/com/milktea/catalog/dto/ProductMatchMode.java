package com.milktea.catalog.dto;

import com.milktea.common.exception.BusinessException;
import java.util.Locale;
import org.springframework.http.HttpStatus;

public enum ProductMatchMode {
    ANY,
    ALL;

    public static ProductMatchMode parse(String raw) {
        if (raw == null) {
            return ANY;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ANY" -> ANY;
            case "ALL" -> ALL;
            default -> throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "Giá trị matchMode không hợp lệ; chỉ chấp nhận ANY hoặc ALL");
        };
    }
}
