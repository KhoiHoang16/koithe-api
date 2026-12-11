package com.milktea.catalog.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.milktea.catalog.dto.ProductResponse;
import com.milktea.catalog.service.ProductExcelService;
import com.milktea.catalog.service.ProductService;
import com.milktea.catalog.service.VariantService;
import com.milktea.common.exception.BusinessException;
import com.milktea.common.exception.GlobalExceptionHandler;
import com.milktea.common.response.ExcelImportResponse;
import com.milktea.common.response.PageResponse;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ProductControllerTest {
    private ProductService products;
    private VariantService variants;
    private ProductExcelService excelService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        products = mock(ProductService.class);
        variants = mock(VariantService.class);
        excelService = mock(ProductExcelService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ProductController(products, variants, excelService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void listDelegatesRepeatedKeywordsMatchModeAndMaxPrice() throws Exception {
        PageResponse<ProductResponse> emptyPage = new PageResponse<>(List.of(), 0, 20, 0, 0);
        when(products.list(eq(1L), isNull(), eq(List.of("matcha", "Oolong")), eq("ANY"), eq(new BigDecimal("35000")), any(Pageable.class)))
                .thenReturn(emptyPage);

        mvc.perform(get("/api/products")
                        .param("categoryId", "1")
                        .param("keywords", "matcha", "Oolong")
                        .param("matchMode", "ANY")
                        .param("maxPrice", "35000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalElements").value(0));

        verify(products).list(eq(1L), isNull(), eq(List.of("matcha", "Oolong")), eq("ANY"), eq(new BigDecimal("35000")), any(Pageable.class));
    }

    @Test
    void listLegacyKeywordAndCategoryIdRemainsCompatible() throws Exception {
        PageResponse<ProductResponse> emptyPage = new PageResponse<>(List.of(), 0, 20, 0, 0);
        when(products.list(eq(1L), eq("matcha"), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(emptyPage);

        mvc.perform(get("/api/products")
                        .param("categoryId", "1")
                        .param("keyword", "matcha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        verify(products).list(eq(1L), eq("matcha"), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void listReturns400WhenMaxPriceIsNegative() throws Exception {
        when(products.list(isNull(), isNull(), isNull(), isNull(), eq(new BigDecimal("-1")), any(Pageable.class)))
                .thenThrow(new BusinessException(HttpStatus.BAD_REQUEST, "Giá tối đa (maxPrice) không được âm"));

        mvc.perform(get("/api/products").param("maxPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void listReturns400WhenMaxPriceIsNonNumeric() throws Exception {
        mvc.perform(get("/api/products").param("maxPrice", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void listReturns400WhenMatchModeIsInvalid() throws Exception {
        when(products.list(isNull(), isNull(), isNull(), eq("INVALID"), isNull(), any(Pageable.class)))
                .thenThrow(new BusinessException(HttpStatus.BAD_REQUEST, "Giá trị matchMode không hợp lệ; chỉ chấp nhận ANY hoặc ALL"));

        mvc.perform(get("/api/products").param("matchMode", "INVALID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void downloadImportTemplateReturnsXlsxAttachment() throws Exception {
        byte[] sampleBytes = new byte[]{1, 2, 3, 4};
        when(excelService.generateImportTemplate()).thenReturn(sampleBytes);

        mvc.perform(get("/api/products/import-template"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"mau-nhap-san-pham.xlsx\""))
                .andExpect(content().bytes(sampleBytes));
    }

    @Test
    void importExcelDelegatesMultipartFileAndFlags() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "products.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                new byte[]{1, 2, 3});
        ExcelImportResponse response = new ExcelImportResponse(
                true, false, "Xem trước", 2, 2, 1, 2, 0, List.of());

        when(excelService.importProducts(any(), eq(true), eq(false))).thenReturn(response);

        mvc.perform(multipart("/api/products/import")
                        .file(file)
                        .param("preview", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.preview").value(true))
                .andExpect(jsonPath("$.data.createdItems").value(1))
                .andExpect(jsonPath("$.data.createdSubItems").value(2));
    }
}
