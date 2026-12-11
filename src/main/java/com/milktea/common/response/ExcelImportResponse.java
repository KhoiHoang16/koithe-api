package com.milktea.common.response;

import java.util.List;

/**
 * Kết quả tổng hợp sau khi nhập hoặc xem trước (preview) dữ liệu từ file Excel.
 */
public record ExcelImportResponse(
        boolean preview,
        boolean saved,
        String summary,
        int totalRows,
        int validRows,
        int createdItems,
        int createdSubItems,
        int errorCount,
        List<ExcelImportError> errors) {}
