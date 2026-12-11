package com.milktea.catalog.service.impl;

import com.milktea.catalog.entity.BienTheSanPham;
import com.milktea.catalog.entity.LoaiSanPham;
import com.milktea.catalog.entity.SanPham;
import com.milktea.catalog.repository.BienTheSanPhamRepository;
import com.milktea.catalog.repository.LoaiSanPhamRepository;
import com.milktea.catalog.repository.SanPhamRepository;
import com.milktea.catalog.service.ProductExcelService;
import com.milktea.common.exception.BusinessException;
import com.milktea.common.response.ExcelImportError;
import com.milktea.common.response.ExcelImportResponse;
import com.milktea.common.util.ExcelHelper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional(readOnly = true)
public class ProductExcelServiceImpl implements ProductExcelService {
    private static final int COLUMN_COUNT = 8;
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");

    private static final String[] HEADERS = {
            "Tên sản phẩm (*)",
            "Tên danh mục (*)",
            "Mô tả",
            "Hình ảnh (URL)",
            "Nổi bật (Có/Không)",
            "Kích cỡ (Size)",
            "Giá bán (VNĐ)",
            "Số lượng tồn"
    };

    private static final int[] COLUMN_WIDTHS = {
            7000, 5500, 8500, 8000, 5000, 4200, 4500, 4200
    };

    private final SanPhamRepository products;
    private final LoaiSanPhamRepository categories;
    private final BienTheSanPhamRepository variants;

    public ProductExcelServiceImpl(
            SanPhamRepository products,
            LoaiSanPhamRepository categories,
            BienTheSanPhamRepository variants) {
        this.products = products;
        this.categories = categories;
        this.variants = variants;
    }

    @Override
    public byte[] generateImportTemplate() {
        List<LoaiSanPham> activeCategories = categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc();
        String sampleCategory = activeCategories.isEmpty() ? "Trà sữa" : activeCategories.get(0).getTenDanhMuc();

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            buildProductTemplateSheet(workbook, sampleCategory);
            buildCategoryGuideSheet(workbook, activeCategories);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "Không thể tạo file Excel mẫu");
        }
    }

    @Override
    @Transactional
    public ExcelImportResponse importProducts(MultipartFile file, boolean preview, boolean skipErrors) {
        try (Workbook workbook = ExcelHelper.openWorkbook(file)) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "File Excel không có sheet dữ liệu nào");
            }
            Sheet sheet = workbook.getSheetAt(0);
            validateHeaderRow(sheet);

            ImportContext context = loadImportContext();
            ParseResult parsed = parseRows(sheet, context);

            if (parsed.totalRows == 0) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "File Excel không có dòng dữ liệu nào");
            }

            if (preview) {
                return buildPreviewResponse(parsed, context);
            }

            if (!parsed.errors.isEmpty() && !skipErrors) {
                return new ExcelImportResponse(
                        false,
                        false,
                        "Phát hiện " + parsed.errors.size() + " dòng lỗi, chưa lưu vào hệ thống",
                        parsed.totalRows,
                        parsed.validRows.size(),
                        0,
                        0,
                        parsed.errors.size(),
                        parsed.errors);
            }

            return persistValidRows(parsed, context);
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Không thể đọc file Excel tải lên");
        }
    }

    private void buildProductTemplateSheet(Workbook workbook, String sampleCategory) {
        Sheet sheet = workbook.createSheet("SanPham");
        CellStyle headerStyle = ExcelHelper.createHeaderStyle(workbook);

        Row headerRow = sheet.createRow(0);
        headerRow.setHeightInPoints(24);
        for (int col = 0; col < HEADERS.length; col++) {
            Cell cell = headerRow.createCell(col);
            cell.setCellValue(HEADERS[col]);
            cell.setCellStyle(headerStyle);
            sheet.setColumnWidth(col, COLUMN_WIDTHS[col]);
        }

        writeSampleRow(sheet.createRow(1), "Trà sữa Matcha (Mẫu)", sampleCategory,
                "Hương vị matcha Nhật Bản", "https://example.com/matcha.jpg", "Có", "M", 45000, 50);
        writeSampleRow(sheet.createRow(2), "Trà sữa Matcha (Mẫu)", sampleCategory,
                "Hương vị matcha Nhật Bản", "https://example.com/matcha.jpg", "Có", "L", 52000, 30);
    }

    private void writeSampleRow(
            Row row, String name, String category, String desc,
            String image, String featured, String size, double price, double stock) {
        row.createCell(0).setCellValue(name);
        row.createCell(1).setCellValue(category);
        row.createCell(2).setCellValue(desc);
        row.createCell(3).setCellValue(image);
        row.createCell(4).setCellValue(featured);
        row.createCell(5).setCellValue(size);
        row.createCell(6).setCellValue(price);
        row.createCell(7).setCellValue(stock);
    }

    private void buildCategoryGuideSheet(Workbook workbook, List<LoaiSanPham> activeCategories) {
        Sheet guide = workbook.createSheet("DanhMucHienCo");
        CellStyle headerStyle = ExcelHelper.createHeaderStyle(workbook);

        Row header = guide.createRow(0);
        header.setHeightInPoints(22);
        Cell h0 = header.createCell(0);
        h0.setCellValue("ID");
        h0.setCellStyle(headerStyle);
        Cell h1 = header.createCell(1);
        h1.setCellValue("Tên danh mục (Copy chính xác sang sheet SanPham)");
        h1.setCellStyle(headerStyle);
        Cell h2 = header.createCell(2);
        h2.setCellValue("Lưu ý nhập liệu");
        h2.setCellStyle(headerStyle);

        guide.setColumnWidth(0, 2500);
        guide.setColumnWidth(1, 11000);
        guide.setColumnWidth(2, 16000);

        String[] notes = {
                "1. Các cột có dấu (*) là bắt buộc.",
                "2. Một sản phẩm có nhiều size (S, M, L): nhập nhiều dòng giống Tên sản phẩm & Danh mục, chỉ khác Kích cỡ & Giá bán.",
                "3. Nếu chỉ tạo sản phẩm chưa cần size: để trống cả Kích cỡ, Giá bán và Số lượng tồn.",
                "4. Cột Nổi bật nhận: Có / Không, true / false, hoặc 1 / 0 (mặc định Không)."
        };

        int maxRows = Math.max(activeCategories.size(), notes.length);
        for (int i = 0; i < maxRows; i++) {
            Row row = guide.createRow(i + 1);
            if (i < activeCategories.size()) {
                LoaiSanPham cat = activeCategories.get(i);
                row.createCell(0).setCellValue(cat.getId());
                row.createCell(1).setCellValue(cat.getTenDanhMuc());
            }
            if (i < notes.length) {
                row.createCell(2).setCellValue(notes[i]);
            }
        }
    }

    private void validateHeaderRow(Sheet sheet) {
        Row header = sheet.getRow(0);
        if (header == null || ExcelHelper.isRowEmpty(header, COLUMN_COUNT)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "File Excel thiếu dòng tiêu đề ở dòng 1");
        }
        DataFormatter formatter = new DataFormatter();
        String firstCol = ExcelHelper.readString(header.getCell(0), formatter);
        String secondCol = ExcelHelper.readString(header.getCell(1), formatter);
        if (firstCol.isEmpty() || secondCol.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Dòng tiêu đề phải có ít nhất cột Tên sản phẩm và Tên danh mục");
        }
    }

    private ImportContext loadImportContext() {
        Map<String, LoaiSanPham> categoryMap = new HashMap<>();
        for (LoaiSanPham cat : categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()) {
            categoryMap.putIfAbsent(ExcelHelper.normalizeKey(cat.getTenDanhMuc()), cat);
        }

        Map<ProductKey, SanPham> productMap = new HashMap<>();
        for (SanPham product : products.findAllByDeletedAtIsNull()) {
            ProductKey key = new ProductKey(product.getDanhMuc().getId(), ExcelHelper.normalizeKey(product.getTenSanPham()));
            productMap.putIfAbsent(key, product);
        }

        Map<Long, Set<String>> existingSizesByProductId = new HashMap<>();
        for (BienTheSanPham variant : variants.findAllByDeletedAtIsNull()) {
            existingSizesByProductId
                    .computeIfAbsent(variant.getSanPham().getId(), ignored -> new HashSet<>())
                    .add(ExcelHelper.normalizeKey(variant.getKichCo()));
        }

        return new ImportContext(categoryMap, productMap, existingSizesByProductId);
    }

    private ParseResult parseRows(Sheet sheet, ImportContext context) {
        DataFormatter formatter = new DataFormatter();
        List<ParsedProductRow> validRows = new ArrayList<>();
        List<ExcelImportError> errors = new ArrayList<>();
        Map<ProductKey, Set<String>> seenBatchSizes = new HashMap<>();
        Set<ProductKey> seenBatchProductOnly = new HashSet<>();
        int totalDataRows = 0;

        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (ExcelHelper.isRowEmpty(row, COLUMN_COUNT)) {
                continue;
            }
            totalDataRows++;
            int excelRowNum = i + 1;
            String rawName = ExcelHelper.readString(row.getCell(0), formatter);
            String identifier = rawName.isEmpty() ? ("Dòng " + excelRowNum) : rawName;

            try {
                ParsedProductRow parsed = parseSingleRow(row, formatter, context, seenBatchSizes, seenBatchProductOnly);
                validRows.add(parsed);
            } catch (IllegalArgumentException ex) {
                errors.add(new ExcelImportError(excelRowNum, identifier, ex.getMessage()));
            }
        }

        return new ParseResult(totalDataRows, validRows, errors);
    }

    private ParsedProductRow parseSingleRow(
            Row row,
            DataFormatter formatter,
            ImportContext context,
            Map<ProductKey, Set<String>> seenBatchSizes,
            Set<ProductKey> seenBatchProductOnly) {
        String tenSanPham = ExcelHelper.readString(row.getCell(0), formatter);
        if (tenSanPham.isEmpty()) {
            throw new IllegalArgumentException("Tên sản phẩm không được để trống");
        }
        if (tenSanPham.length() > 255) {
            throw new IllegalArgumentException("Tên sản phẩm vượt quá 255 ký tự");
        }

        String tenDanhMuc = ExcelHelper.readString(row.getCell(1), formatter);
        if (tenDanhMuc.isEmpty()) {
            throw new IllegalArgumentException("Tên danh mục không được để trống");
        }
        LoaiSanPham danhMuc = context.categoriesByName.get(ExcelHelper.normalizeKey(tenDanhMuc));
        if (danhMuc == null) {
            throw new IllegalArgumentException("Không tìm thấy danh mục '" + tenDanhMuc + "'");
        }

        String moTa = emptyToNull(ExcelHelper.readString(row.getCell(2), formatter));
        String hinhAnh = emptyToNull(ExcelHelper.readString(row.getCell(3), formatter));
        if (hinhAnh != null && hinhAnh.length() > 2048) {
            throw new IllegalArgumentException("Đường dẫn hình ảnh vượt quá 2048 ký tự");
        }
        boolean noiBat = ExcelHelper.readBoolean(row.getCell(4), formatter, false, "Nổi bật");

        String kichCo = ExcelHelper.readString(row.getCell(5), formatter);
        if (kichCo.length() > 50) {
            throw new IllegalArgumentException("Kích cỡ vượt quá 50 ký tự");
        }
        BigDecimal giaBan = ExcelHelper.readBigDecimal(row.getCell(6), formatter, "Giá bán");
        BigDecimal soLuongTon = ExcelHelper.readBigDecimal(row.getCell(7), formatter, "Số lượng tồn");

        boolean hasVariantData = validateVariantFields(kichCo, giaBan, soLuongTon);

        ProductKey productKey = new ProductKey(danhMuc.getId(), ExcelHelper.normalizeKey(tenSanPham));
        SanPham existingProduct = context.productsByKey.get(productKey);

        if (hasVariantData) {
            String normalizedSize = ExcelHelper.normalizeKey(kichCo);
            if (existingProduct != null) {
                Set<String> dbSizes = context.existingSizesByProductId.getOrDefault(existingProduct.getId(), Set.of());
                if (dbSizes.contains(normalizedSize)) {
                    throw new IllegalArgumentException("Sản phẩm '" + tenSanPham + "' đã có kích cỡ '" + kichCo + "' trong hệ thống");
                }
            }
            Set<String> batchSizes = seenBatchSizes.computeIfAbsent(productKey, ignored -> new HashSet<>());
            if (!batchSizes.add(normalizedSize)) {
                throw new IllegalArgumentException("Trùng kích cỡ '" + kichCo + "' cho sản phẩm '" + tenSanPham + "' trong file Excel");
            }
        } else {
            if (existingProduct != null) {
                throw new IllegalArgumentException("Sản phẩm '" + tenSanPham + "' đã tồn tại trong danh mục '" + danhMuc.getTenDanhMuc() + "'");
            }
            if (seenBatchProductOnly.contains(productKey) || seenBatchSizes.containsKey(productKey)) {
                throw new IllegalArgumentException("Trùng sản phẩm '" + tenSanPham + "' trong file Excel");
            }
            seenBatchProductOnly.add(productKey);
        }

        return new ParsedProductRow(
                productKey,
                danhMuc,
                tenSanPham,
                moTa,
                hinhAnh,
                noiBat,
                hasVariantData ? kichCo : null,
                giaBan,
                soLuongTon);
    }

    private boolean validateVariantFields(String kichCo, BigDecimal giaBan, BigDecimal soLuongTon) {
        boolean hasSize = !kichCo.isEmpty();
        boolean hasPrice = giaBan != null;
        boolean hasStock = soLuongTon != null;

        if (!hasSize && !hasPrice && !hasStock) {
            return false;
        }
        if (!hasSize) {
            throw new IllegalArgumentException(hasPrice
                    ? "Đã nhập giá bán thì phải nhập kích cỡ (Size)"
                    : "Đã nhập số lượng tồn thì phải nhập kích cỡ và giá bán");
        }
        if (!hasPrice || giaBan.compareTo(MIN_PRICE) < 0) {
            throw new IllegalArgumentException("Giá bán phải lớn hơn 0 khi có kích cỡ");
        }
        if (hasStock && soLuongTon.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Số lượng tồn không được âm");
        }
        return true;
    }

    private ExcelImportResponse buildPreviewResponse(ParseResult parsed, ImportContext context) {
        Set<ProductKey> newProducts = new HashSet<>();
        int newVariants = 0;
        for (ParsedProductRow row : parsed.validRows) {
            if (!context.productsByKey().containsKey(row.productKey())) {
                newProducts.add(row.productKey());
            }
            if (row.kichCo() != null) {
                newVariants++;
            }
        }
        String summary = String.format(
                "Xem trước: %d dòng hợp lệ, %d dòng lỗi (không lưu dữ liệu)",
                parsed.validRows.size(),
                parsed.errors.size());
        return new ExcelImportResponse(
                true,
                false,
                summary,
                parsed.totalRows,
                parsed.validRows.size(),
                newProducts.size(),
                newVariants,
                parsed.errors.size(),
                parsed.errors);
    }

    private ExcelImportResponse persistValidRows(ParseResult parsed, ImportContext context) {
        int createdProducts = 0;
        int createdVariants = 0;

        for (ParsedProductRow row : parsed.validRows) {
            SanPham product = context.productsByKey.get(row.productKey());
            if (product == null) {
                product = new SanPham();
                product.setDanhMuc(row.danhMuc());
                product.setTenSanPham(row.tenSanPham());
                product.setMoTa(row.moTa());
                product.setHinhAnh(row.hinhAnh());
                product.setNoiBat(row.noiBat());
                product = products.save(product);
                context.productsByKey.put(row.productKey(), product);
                createdProducts++;
            }

            if (row.kichCo() != null) {
                BienTheSanPham variant = new BienTheSanPham();
                variant.setSanPham(product);
                variant.setKichCo(row.kichCo());
                variant.setGiaBan(row.giaBan());
                if (row.soLuongTon() != null) {
                    variant.setSoLuongTon(row.soLuongTon());
                    variant.setConHang(row.soLuongTon().compareTo(BigDecimal.ZERO) > 0);
                }
                variants.save(variant);
                createdVariants++;
            }
        }

        String summary = String.format(
                "Nhập thành công %d sản phẩm mới và %d biến thể (%d dòng lỗi bị bỏ qua)",
                createdProducts,
                createdVariants,
                parsed.errors.size());
        return new ExcelImportResponse(
                false,
                true,
                summary,
                parsed.totalRows,
                parsed.validRows.size(),
                createdProducts,
                createdVariants,
                parsed.errors.size(),
                parsed.errors);
    }

    private String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private record ProductKey(Long categoryId, String normalizedName) {}

    private record ParsedProductRow(
            ProductKey productKey,
            LoaiSanPham danhMuc,
            String tenSanPham,
            String moTa,
            String hinhAnh,
            boolean noiBat,
            String kichCo,
            BigDecimal giaBan,
            BigDecimal soLuongTon) {}

    private record ImportContext(
            Map<String, LoaiSanPham> categoriesByName,
            Map<ProductKey, SanPham> productsByKey,
            Map<Long, Set<String>> existingSizesByProductId) {}

    private record ParseResult(
            int totalRows,
            List<ParsedProductRow> validRows,
            List<ExcelImportError> errors) {}
}
