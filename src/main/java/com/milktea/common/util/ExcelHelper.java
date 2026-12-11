package com.milktea.common.util;

import com.milktea.common.exception.BusinessException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.Locale;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

/**
 * Tiện ích dùng chung để kiểm tra file Excel, đọc giá trị ô an toàn và định dạng file mẫu.
 */
public final class ExcelHelper {
    private ExcelHelper() {}

    public static void validateExcelFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Vui lòng chọn file Excel không rỗng");
        }
        String name = file.getOriginalFilename();
        if (name == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Tên file không hợp lệ");
        }
        String lower = name.trim().toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Chỉ hỗ trợ file Excel định dạng .xlsx hoặc .xls");
        }
    }

    public static Workbook openWorkbook(MultipartFile file) {
        validateExcelFile(file);
        try (InputStream is = file.getInputStream()) {
            return WorkbookFactory.create(is);
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Không thể đọc nội dung file Excel. Vui lòng kiểm tra lại định dạng file");
        }
    }

    public static boolean isRowEmpty(Row row, int columnCount) {
        if (row == null) {
            return true;
        }
        DataFormatter formatter = new DataFormatter();
        for (int col = 0; col < columnCount; col++) {
            String value = readString(row.getCell(col), formatter);
            if (!value.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static String readString(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return "";
        }
        return formatter.formatCellValue(cell).trim();
    }

    public static BigDecimal readBigDecimal(Cell cell, DataFormatter formatter, String fieldName) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        if (type == CellType.BLANK) {
            return null;
        }
        if (type == CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue());
        }
        String raw = formatter.formatCellValue(cell).trim();
        if (raw.isEmpty()) {
            return null;
        }
        // Loại bỏ khoảng trắng và dấu phân cách hàng nghìn phổ biến khi nhập dạng text
        String normalized = raw.replace(" ", "").replace(",", "");
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " không đúng định dạng số ('" + raw + "')");
        }
    }

    public static boolean readBoolean(Cell cell, DataFormatter formatter, boolean defaultValue, String fieldName) {
        if (cell == null) {
            return defaultValue;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        if (type == CellType.BOOLEAN) {
            return cell.getBooleanCellValue();
        }
        if (type == CellType.NUMERIC) {
            double num = cell.getNumericCellValue();
            if (num == 1.0) return true;
            if (num == 0.0) return false;
            throw new IllegalArgumentException(fieldName + " phải là true/false hoặc 1/0");
        }
        String raw = formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT);
        if (raw.isEmpty()) {
            return defaultValue;
        }
        return switch (raw) {
            case "true", "1", "có", "co", "yes", "y", "x" -> true;
            case "false", "0", "không", "khong", "no", "n" -> false;
            default -> throw new IllegalArgumentException(fieldName + " không hợp lệ ('" + raw + "'), chỉ nhận true/false hoặc Có/Không");
        };
    }

    public static CellStyle createHeaderStyle(Workbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.SEA_GREEN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    public static String normalizeKey(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
