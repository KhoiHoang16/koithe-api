package com.milktea.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;

import com.milktea.catalog.dto.ProductMatchMode;
import com.milktea.catalog.mapper.ProductMapper;
import com.milktea.catalog.repository.BienTheSanPhamRepository;
import com.milktea.catalog.repository.LoaiSanPhamRepository;
import com.milktea.catalog.repository.SanPhamRepository;
import com.milktea.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {
    @Mock SanPhamRepository products;
    @Mock LoaiSanPhamRepository categories;
    @Mock BienTheSanPhamRepository variants;
    @Mock ProductMapper mapper;

    ProductServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ProductServiceImpl(products, categories, variants, mapper);
    }

    @Test
    void parseMatchModeDefaultsToAnyAndAcceptsCaseInsensitiveValues() {
        assertEquals(ProductMatchMode.ANY, ProductMatchMode.parse(null));
        assertEquals(ProductMatchMode.ANY, ProductMatchMode.parse("any"));
        assertEquals(ProductMatchMode.ALL, ProductMatchMode.parse(" all "));
    }

    @Test
    void listRejectsNegativeMaxPriceWithBadRequest() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.list(
                null,
                null,
                List.of("matcha"),
                "ANY",
                new BigDecimal("-1000"),
                PageRequest.of(0, 20)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(products, variants);
    }

    @Test
    void listRejectsInvalidMatchModeWithBadRequest() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.list(
                null,
                null,
                List.of("matcha"),
                "INVALID",
                null,
                PageRequest.of(0, 20)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(products, variants);
    }

    @Test
    void listRejectsBlankMatchModeWithBadRequest() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.list(
                null,
                null,
                List.of("matcha"),
                "   ",
                null,
                PageRequest.of(0, 20)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verifyNoInteractions(products, variants);
    }
}
