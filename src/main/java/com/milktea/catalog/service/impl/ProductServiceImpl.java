package com.milktea.catalog.service.impl;

import com.milktea.catalog.dto.*;
import com.milktea.catalog.entity.*;
import com.milktea.catalog.mapper.ProductMapper;
import com.milktea.catalog.repository.*;
import com.milktea.catalog.service.ProductService;
import com.milktea.common.exception.BusinessException;
import com.milktea.common.response.PageResponse;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {
    private final SanPhamRepository products;
    private final LoaiSanPhamRepository categories;
    private final BienTheSanPhamRepository variants;
    private final ProductMapper mapper;

    public ProductServiceImpl(
            SanPhamRepository products,
            LoaiSanPhamRepository categories,
            BienTheSanPhamRepository variants,
            ProductMapper mapper) {
        this.products = products;
        this.categories = categories;
        this.variants = variants;
        this.mapper = mapper;
    }

    @Override
    public PageResponse<ProductResponse> list(
            Long categoryId,
            String keyword,
            List<String> keywords,
            String matchMode,
            BigDecimal maxPrice,
            Pageable pageable) {
        ProductMatchMode resolvedMode = ProductMatchMode.parse(matchMode);
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Giá tối đa (maxPrice) không được âm");
        }

        List<String> normalizedKeywords = normalizeKeywords(keywords);
        boolean useMultiKeywords = !normalizedKeywords.isEmpty();
        String legacyKeyword = !useMultiKeywords && keyword != null && !keyword.isBlank()
                ? keyword.trim().toLowerCase(Locale.ROOT)
                : null;

        Specification<SanPham> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (categoryId != null) {
                predicates.add(cb.equal(root.get("danhMuc").get("id"), categoryId));
            }

            if (useMultiKeywords) {
                Predicate[] termPredicates = normalizedKeywords.stream()
                        .map(term -> cb.like(
                                cb.lower(root.get("tenSanPham")),
                                "%" + escapeLike(term) + "%",
                                '\\'))
                        .toArray(Predicate[]::new);
                predicates.add(resolvedMode == ProductMatchMode.ALL
                        ? cb.and(termPredicates)
                        : cb.or(termPredicates));
            } else if (legacyKeyword != null) {
                predicates.add(cb.like(
                        cb.lower(root.get("tenSanPham")),
                        "%" + escapeLike(legacyKeyword) + "%",
                        '\\'));
            }

            if (maxPrice != null) {
                Subquery<Long> variantSubquery = query.subquery(Long.class);
                Root<BienTheSanPham> variantRoot = variantSubquery.from(BienTheSanPham.class);
                variantSubquery.select(cb.literal(1L)).where(
                        cb.equal(variantRoot.get("sanPham"), root),
                        cb.isNull(variantRoot.get("deletedAt")),
                        cb.lessThanOrEqualTo(variantRoot.get("giaBan"), maxPrice));
                predicates.add(cb.exists(variantSubquery));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<SanPham> page = products.findAll(spec, pageable);
        List<SanPham> content = page.getContent();
        Map<Long, BigDecimal> minimumPrices = minimumPrices(content);
        return PageResponse.from(page.map(item -> toResponse(item, minimumPrices.get(item.getId()))));
    }

    @Override
    public ProductResponse get(Long id) {
        SanPham item = product(id);
        return toResponse(item, minimumPrices(List.of(item)).get(item.getId()));
    }

    @Override
    @Transactional
    public ProductResponse create(ProductRequest r) {
        SanPham p = new SanPham();
        apply(p, r);
        return toResponse(products.save(p), null);
    }

    @Override
    @Transactional
    public ProductResponse update(Long id, ProductRequest r) {
        SanPham p = product(id);
        apply(p, r);
        return toResponse(p, minimumPrices(List.of(p)).get(p.getId()));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        product(id).markDeleted();
    }

    private List<String> normalizeKeywords(List<String> rawKeywords) {
        if (rawKeywords == null || rawKeywords.isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String raw : rawKeywords) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                unique.add(trimmed.toLowerCase(Locale.ROOT));
            }
        }
        return List.copyOf(unique);
    }

    private String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private void apply(SanPham p, ProductRequest r) {
        p.setDanhMuc(category(r.maDanhMuc()));
        p.setTenSanPham(r.tenSanPham().trim());
        p.setMoTa(r.moTa());
        p.setHinhAnh(r.hinhAnh());
        p.setNoiBat(r.noiBat());
    }

    private Map<Long, BigDecimal> minimumPrices(List<SanPham> items) {
        if (items.isEmpty()) {
            return Map.of();
        }
        return variants.findMinimumPricesByProductIds(items.stream().map(SanPham::getId).toList()).stream()
                .collect(Collectors.toMap(ProductMinPrice::getProductId, ProductMinPrice::getMinPrice));
    }

    private ProductResponse toResponse(SanPham item, BigDecimal minPrice) {
        ProductResponse mapped = mapper.toResponse(item);
        return new ProductResponse(
                mapped.id(),
                mapped.maDanhMuc(),
                mapped.tenDanhMuc(),
                mapped.tenSanPham(),
                mapped.moTa(),
                mapped.hinhAnh(),
                mapped.noiBat(),
                minPrice,
                mapped.createdAt(),
                mapped.updatedAt());
    }

    private SanPham product(Long id) {
        return products.findById(id)
                .filter(p -> p.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy sản phẩm"));
    }

    private LoaiSanPham category(Long id) {
        return categories.findById(id)
                .filter(c -> c.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Không tìm thấy danh mục"));
    }
}
