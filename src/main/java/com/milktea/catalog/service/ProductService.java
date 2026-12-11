package com.milktea.catalog.service;

import com.milktea.catalog.dto.*;
import com.milktea.common.response.PageResponse;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Pageable;

public interface ProductService {
    default PageResponse<ProductResponse> list(Long categoryId, String keyword, Pageable pageable) {
        return list(categoryId, keyword, null, null, null, pageable);
    }

    PageResponse<ProductResponse> list(
            Long categoryId,
            String keyword,
            List<String> keywords,
            String matchMode,
            BigDecimal maxPrice,
            Pageable pageable);

    ProductResponse get(Long id);

    ProductResponse create(ProductRequest request);

    ProductResponse update(Long id, ProductRequest request);

    void delete(Long id);
}
