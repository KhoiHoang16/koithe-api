package com.milktea.common.response;

/**
 * Chi tiết lỗi của một dòng khi đọc hoặc kiểm tra file Excel.
 */
public record ExcelImportError(int rowNumber, String identifier, String message) {}
