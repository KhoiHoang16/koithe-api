package com.milktea.catalog.service;

import com.milktea.common.response.ExcelImportResponse;
import org.springframework.web.multipart.MultipartFile;

/**
 * Dịch vụ xử lý xuất file mẫu và nhập hàng loạt sản phẩm (kèm biến thể) từ Excel.
 */
public interface ProductExcelService {
    byte[] generateImportTemplate();

    ExcelImportResponse importProducts(MultipartFile file, boolean preview, boolean skipErrors);
}
