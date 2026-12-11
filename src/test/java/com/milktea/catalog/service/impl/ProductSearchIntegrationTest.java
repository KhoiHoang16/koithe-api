package com.milktea.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.milktea.catalog.dto.ProductResponse;
import com.milktea.catalog.entity.BienTheSanPham;
import com.milktea.catalog.entity.LoaiSanPham;
import com.milktea.catalog.entity.SanPham;
import com.milktea.catalog.mapper.ProductMapperImpl;
import com.milktea.catalog.repository.BienTheSanPhamRepository;
import com.milktea.catalog.repository.LoaiSanPhamRepository;
import com.milktea.catalog.repository.SanPhamRepository;
import com.milktea.catalog.service.ProductService;
import com.milktea.common.response.PageResponse;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:product_search_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ProductServiceImpl.class, ProductMapperImpl.class})
class ProductSearchIntegrationTest {

    @Autowired ProductService productService;
    @Autowired SanPhamRepository sanPhamRepository;
    @Autowired LoaiSanPhamRepository loaiSanPhamRepository;
    @Autowired BienTheSanPhamRepository bienTheRepository;

    private LoaiSanPham teaCategory;
    private LoaiSanPham coffeeCategory;

    @BeforeEach
    void setUp() {
        sanPhamRepository.findAll().forEach(SanPham::markDeleted);
        sanPhamRepository.flush();

        teaCategory = saveCategory("Trà sữa kiểm thử");
        coffeeCategory = saveCategory("Cà phê kiểm thử");

        SanPham matcha = saveProduct(teaCategory, "Trà sữa matcha");
        saveVariant(matcha, "M", new BigDecimal("38000"));
        saveVariant(matcha, "L", new BigDecimal("45000"));
        BienTheSanPham deletedCheaperVariant = saveVariant(matcha, "XS", new BigDecimal("20000"));
        deletedCheaperVariant.markDeleted();

        SanPham oolong = saveProduct(teaCategory, "Trà sữa Oolong nướng");
        saveVariant(oolong, "M", new BigDecimal("35000"));
        saveVariant(oolong, "L", new BigDecimal("42000"));

        SanPham pearl = saveProduct(teaCategory, "Trà sữa trân châu");
        saveVariant(pearl, "M", new BigDecimal("35000"));

        SanPham deletedProduct = saveProduct(teaCategory, "Trà sữa matcha đã xóa");
        saveVariant(deletedProduct, "M", new BigDecimal("30000"));
        deletedProduct.markDeleted();

        sanPhamRepository.flush();
        bienTheRepository.flush();
    }

    @Test
    void keywordsMatchaAndOolongWithAnyReturnsBothProductsWithoutDuplicates() {
        PageResponse<ProductResponse> result = productService.list(
                null,
                null,
                List.of("matcha", "Oolong"),
                "ANY",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(2L, result.totalElements());
        assertEquals(List.of("Trà sữa matcha", "Trà sữa Oolong nướng"),
                result.content().stream().map(ProductResponse::tenSanPham).toList());
        assertEquals(0, new BigDecimal("38000.00").compareTo(result.content().get(0).giaTu()));
        assertEquals(0, new BigDecimal("35000.00").compareTo(result.content().get(1).giaTu()));
    }

    @Test
    void keywordsMatchaAndOolongWithDefaultMatchModeUsesAny() {
        PageResponse<ProductResponse> result = productService.list(
                null,
                null,
                List.of("matcha", "Oolong"),
                null,
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(2L, result.totalElements());
        assertEquals(List.of("Trà sữa matcha", "Trà sữa Oolong nướng"),
                result.content().stream().map(ProductResponse::tenSanPham).toList());
    }

    @Test
    void keywordsMatchaAndOolongWithAllReturnsEmpty() {
        PageResponse<ProductResponse> result = productService.list(
                null,
                null,
                List.of("matcha", "Oolong"),
                "ALL",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(0L, result.totalElements());
        assertTrue(result.content().isEmpty());
    }

    @Test
    void keywordsAnyCombinedWithMaxPrice35000ReturnsOnlyOolong() {
        PageResponse<ProductResponse> result = productService.list(
                null,
                null,
                List.of("matcha", "Oolong"),
                "ANY",
                new BigDecimal("35000"),
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(1L, result.totalElements());
        assertEquals("Trà sữa Oolong nướng", result.content().get(0).tenSanPham());
        assertEquals(0, new BigDecimal("35000.00").compareTo(result.content().get(0).giaTu()));
    }

    @Test
    void keywordsAllMatchesMultiplePhrasesWithinSameProduct() {
        PageResponse<ProductResponse> result = productService.list(
                null,
                null,
                List.of("trà sữa", "nướng"),
                "ALL",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(1L, result.totalElements());
        assertEquals("Trà sữa Oolong nướng", result.content().get(0).tenSanPham());
    }

    @Test
    void multiWordPhraseIsMatchedIntactAndNotSplit() {
        SanPham taro = saveProduct(teaCategory, "Trà sữa khoai môn");
        saveVariant(taro, "M", new BigDecimal("36000"));
        sanPhamRepository.flush();
        bienTheRepository.flush();

        PageResponse<ProductResponse> matched = productService.list(
                null,
                null,
                List.of("khoai môn"),
                "ANY",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(1L, matched.totalElements());
        assertEquals("Trà sữa khoai môn", matched.content().get(0).tenSanPham());

        PageResponse<ProductResponse> notSplitMatch = productService.list(
                null,
                null,
                List.of("khoai nướng"),
                "ANY",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(0L, notSplitMatch.totalElements());
    }

    @Test
    void legacyKeywordRemainsSupportedWhenKeywordsAbsentOrBlank() {
        PageResponse<ProductResponse> legacyOnly = productService.list(
                null,
                "matcha",
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(1L, legacyOnly.totalElements());
        assertEquals("Trà sữa matcha", legacyOnly.content().get(0).tenSanPham());

        PageResponse<ProductResponse> blankKeywordsFallback = productService.list(
                null,
                "trân châu",
                Arrays.asList("   ", "", null),
                "ANY",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(1L, blankKeywordsFallback.totalElements());
        assertEquals("Trà sữa trân châu", blankKeywordsFallback.content().get(0).tenSanPham());
    }

    @Test
    void keywordsTrimDeduplicateIgnoreCaseAndOverrideLegacyKeyword() {
        PageResponse<ProductResponse> result = productService.list(
                null,
                "trân châu",
                Arrays.asList("  MATCHA ", "matcha", "   ", " oolong  "),
                "ANY",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(2L, result.totalElements());
        assertEquals(List.of("Trà sữa matcha", "Trà sữa Oolong nướng"),
                result.content().stream().map(ProductResponse::tenSanPham).toList());
    }

    @Test
    void categoryIdAndKeywordsOrGroupCombineWithAndLogic() {
        SanPham coffeeMatcha = saveProduct(coffeeCategory, "Cà phê matcha");
        saveVariant(coffeeMatcha, "M", new BigDecimal("30000"));
        sanPhamRepository.flush();
        bienTheRepository.flush();

        PageResponse<ProductResponse> result = productService.list(
                teaCategory.getId(),
                null,
                List.of("matcha", "Oolong"),
                "ANY",
                null,
                PageRequest.of(0, 20, Sort.by("id").ascending()));

        assertEquals(2L, result.totalElements());
        assertEquals(List.of("Trà sữa matcha", "Trà sữa Oolong nướng"),
                result.content().stream().map(ProductResponse::tenSanPham).toList());
    }

    @Test
    void paginationPreservesAccurateTotalElementsWithoutVariantDuplicates() {
        PageResponse<ProductResponse> page0 = productService.list(
                null,
                null,
                List.of("matcha", "Oolong"),
                "ANY",
                null,
                PageRequest.of(0, 1, Sort.by("id").ascending()));

        PageResponse<ProductResponse> page1 = productService.list(
                null,
                null,
                List.of("matcha", "Oolong"),
                "ANY",
                null,
                PageRequest.of(1, 1, Sort.by("id").ascending()));

        assertEquals(2L, page0.totalElements());
        assertEquals(2, page0.totalPages());
        assertEquals(1, page0.content().size());
        assertEquals("Trà sữa matcha", page0.content().get(0).tenSanPham());

        assertEquals(2L, page1.totalElements());
        assertEquals(1, page1.content().size());
        assertEquals("Trà sữa Oolong nướng", page1.content().get(0).tenSanPham());
    }

    private LoaiSanPham saveCategory(String name) {
        LoaiSanPham category = new LoaiSanPham();
        category.setTenDanhMuc(name);
        return loaiSanPhamRepository.save(category);
    }

    private SanPham saveProduct(LoaiSanPham category, String name) {
        SanPham product = new SanPham();
        product.setDanhMuc(category);
        product.setTenSanPham(name);
        return sanPhamRepository.save(product);
    }

    private BienTheSanPham saveVariant(SanPham product, String size, BigDecimal price) {
        BienTheSanPham variant = new BienTheSanPham();
        variant.setSanPham(product);
        variant.setKichCo(size);
        variant.setGiaBan(price);
        variant.setSoLuongTon(BigDecimal.TEN);
        variant.setConHang(true);
        return bienTheRepository.save(variant);
    }
}
