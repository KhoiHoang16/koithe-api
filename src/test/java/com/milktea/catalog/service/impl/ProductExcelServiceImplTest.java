package com.milktea.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.milktea.catalog.entity.BienTheSanPham;
import com.milktea.catalog.entity.LoaiSanPham;
import com.milktea.catalog.entity.SanPham;
import com.milktea.catalog.repository.BienTheSanPhamRepository;
import com.milktea.catalog.repository.LoaiSanPhamRepository;
import com.milktea.catalog.repository.SanPhamRepository;
import com.milktea.common.exception.BusinessException;
import com.milktea.common.response.ExcelImportResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ProductExcelServiceImplTest {
    @Mock SanPhamRepository products;
    @Mock LoaiSanPhamRepository categories;
    @Mock BienTheSanPhamRepository variants;

    ProductExcelServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductExcelServiceImpl(products, categories, variants);
    }

    @Test
    void generateImportTemplateCreatesWorkbookWithProductAndCategorySheets() throws Exception {
        LoaiSanPham cat = category(1L, "Trà sữa");
        when(categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()).thenReturn(List.of(cat));

        byte[] bytes = service.generateImportTemplate();
        assertTrue(bytes.length > 0);

        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            assertEquals(2, wb.getNumberOfSheets());
            assertEquals("SanPham", wb.getSheetName(0));
            assertEquals("DanhMucHienCo", wb.getSheetName(1));
            assertEquals("Trà sữa", wb.getSheetAt(1).getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test
    void importGroupsVariantsUnderSameProductAndPersists() throws Exception {
        LoaiSanPham cat = category(1L, "Trà sữa");
        when(categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()).thenReturn(List.of(cat));
        when(products.findAllByDeletedAtIsNull()).thenReturn(List.of());
        when(variants.findAllByDeletedAtIsNull()).thenReturn(List.of());

        AtomicLong productIdSeq = new AtomicLong(10L);
        when(products.save(any(SanPham.class))).thenAnswer(inv -> {
            SanPham p = inv.getArgument(0);
            p.setId(productIdSeq.getAndIncrement());
            return p;
        });
        when(variants.save(any(BienTheSanPham.class))).thenAnswer(inv -> inv.getArgument(0));

        byte[] xlsx = buildWorkbook(
                new Object[]{"Trà sữa Oolong", "trà sữa", "Thơm béo", "https://img/1.jpg", "Có", "M", 42000, 20},
                new Object[]{"Trà sữa Oolong", "Trà sữa", "Thơm béo", "https://img/1.jpg", "Có", "L", 49000, 0},
                new Object[]{"Trà đào cam sả", "Trà sữa", null, null, "Không", null, null, null}
        );

        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        ExcelImportResponse result = service.importProducts(file, false, false);

        assertFalse(result.preview());
        assertTrue(result.saved());
        assertEquals(3, result.totalRows());
        assertEquals(3, result.validRows());
        assertEquals(2, result.createdItems());
        assertEquals(2, result.createdSubItems());
        assertEquals(0, result.errorCount());

        verify(products, times(2)).save(any(SanPham.class));
        verify(variants, times(2)).save(any(BienTheSanPham.class));
    }

    @Test
    void importAddsNewVariantToExistingProductWithoutCreatingDuplicateProduct() throws Exception {
        LoaiSanPham cat = category(1L, "Trà sữa");
        SanPham existing = new SanPham();
        existing.setId(5L);
        existing.setDanhMuc(cat);
        existing.setTenSanPham("Matcha Latte");

        BienTheSanPham existingSizeM = new BienTheSanPham();
        existingSizeM.setId(50L);
        existingSizeM.setSanPham(existing);
        existingSizeM.setKichCo("M");

        when(categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()).thenReturn(List.of(cat));
        when(products.findAllByDeletedAtIsNull()).thenReturn(List.of(existing));
        when(variants.findAllByDeletedAtIsNull()).thenReturn(List.of(existingSizeM));
        when(variants.save(any(BienTheSanPham.class))).thenAnswer(inv -> inv.getArgument(0));

        byte[] xlsx = buildWorkbook(
                new Object[]{"matcha latte", "Trà sữa", null, null, "false", "L", 55000, 15}
        );

        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        ExcelImportResponse result = service.importProducts(file, false, false);

        assertTrue(result.saved());
        assertEquals(0, result.createdItems());
        assertEquals(1, result.createdSubItems());
        verify(products, never()).save(any(SanPham.class));
        verify(variants, times(1)).save(any(BienTheSanPham.class));
    }

    @Test
    void importAbortsSaveWhenErrorsExistAndSkipErrorsIsFalse() throws Exception {
        LoaiSanPham cat = category(1L, "Trà sữa");
        when(categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()).thenReturn(List.of(cat));
        when(products.findAllByDeletedAtIsNull()).thenReturn(List.of());
        when(variants.findAllByDeletedAtIsNull()).thenReturn(List.of());

        byte[] xlsx = buildWorkbook(
                new Object[]{"Trà sữa Bạc Hà", "Trà sữa", null, null, "Có", "M", 40000, 10},
                new Object[]{"Trà lỗi danh mục", "Danh mục ảo", null, null, "Không", "M", 35000, 5},
                new Object[]{"Trà âm giá", "Trà sữa", null, null, "Không", "M", -1000, 5}
        );

        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        ExcelImportResponse result = service.importProducts(file, false, false);

        assertFalse(result.saved());
        assertEquals(3, result.totalRows());
        assertEquals(1, result.validRows());
        assertEquals(2, result.errorCount());
        assertEquals(0, result.createdItems());
        assertEquals(3, result.errors().get(0).rowNumber());
        assertEquals(4, result.errors().get(1).rowNumber());
        verify(products, never()).save(any());
        verify(variants, never()).save(any());
    }

    @Test
    void importPersistsValidRowsWhenSkipErrorsIsTrue() throws Exception {
        LoaiSanPham cat = category(1L, "Trà sữa");
        when(categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()).thenReturn(List.of(cat));
        when(products.findAllByDeletedAtIsNull()).thenReturn(List.of());
        when(variants.findAllByDeletedAtIsNull()).thenReturn(List.of());
        when(products.save(any(SanPham.class))).thenAnswer(inv -> {
            SanPham p = inv.getArgument(0);
            p.setId(99L);
            return p;
        });
        when(variants.save(any(BienTheSanPham.class))).thenAnswer(inv -> inv.getArgument(0));

        byte[] xlsx = buildWorkbook(
                new Object[]{"Trà sữa Bạc Hà", "Trà sữa", null, null, "Có", "M", 40000, 10},
                new Object[]{"Trà sữa Bạc Hà", "Trà sữa", null, null, "Có", "M", 45000, 5}
        );

        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        ExcelImportResponse result = service.importProducts(file, false, true);

        assertTrue(result.saved());
        assertEquals(1, result.createdItems());
        assertEquals(1, result.createdSubItems());
        assertEquals(1, result.errorCount());
        assertEquals(3, result.errors().get(0).rowNumber());
    }

    @Test
    void previewModeDoesNotPersistData() throws Exception {
        LoaiSanPham cat = category(1L, "Trà sữa");
        when(categories.findAllByDeletedAtIsNullOrderByTenDanhMucAsc()).thenReturn(List.of(cat));
        when(products.findAllByDeletedAtIsNull()).thenReturn(List.of());
        when(variants.findAllByDeletedAtIsNull()).thenReturn(List.of());

        byte[] xlsx = buildWorkbook(
                new Object[]{"Hồng trà", "Trà sữa", null, null, "false", "M", 30000, 10}
        );

        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsx);

        ExcelImportResponse result = service.importProducts(file, true, false);

        assertTrue(result.preview());
        assertFalse(result.saved());
        assertEquals(1, result.createdItems());
        assertEquals(1, result.createdSubItems());
        verify(products, never()).save(any());
        verify(variants, never()).save(any());
    }

    @Test
    void importRejectsNonExcelExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "products.csv", "text/csv", "a,b,c".getBytes());

        assertThrows(BusinessException.class, () -> service.importProducts(file, false, false));
    }

    private LoaiSanPham category(Long id, String name) {
        LoaiSanPham cat = new LoaiSanPham();
        cat.setId(id);
        cat.setTenDanhMuc(name);
        return cat;
    }

    private byte[] buildWorkbook(Object[]... rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("SanPham");
            Row header = sheet.createRow(0);
            String[] cols = {"Tên sản phẩm", "Tên danh mục", "Mô tả", "Hình ảnh", "Nổi bật", "Kích cỡ", "Giá bán", "Số lượng tồn"};
            for (int c = 0; c < cols.length; c++) {
                header.createCell(c).setCellValue(cols[c]);
            }
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                Object[] data = rows[r];
                for (int c = 0; c < data.length; c++) {
                    Object val = data[c];
                    if (val == null) continue;
                    if (val instanceof Number n) {
                        row.createCell(c).setCellValue(n.doubleValue());
                    } else {
                        row.createCell(c).setCellValue(val.toString());
                    }
                }
            }
            wb.write(out);
            return out.toByteArray();
        }
    }
}
