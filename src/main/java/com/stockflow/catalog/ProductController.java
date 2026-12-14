package com.stockflow.catalog;

import com.stockflow.catalog.dto.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public Page<ProductResponse> browse(@RequestParam(required = false) Long categoryId,
                                        @RequestParam(required = false) String search,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size,
                                        @RequestParam(required = false) java.math.BigDecimal min,
                                        @RequestParam(required = false) java.math.BigDecimal max,
                                        @RequestParam(defaultValue = "false") boolean inStock,
                                        @RequestParam(defaultValue = "newest") String sort) {
        return productService.browse(categoryId, search, page, size, min, max, inStock, sort);
    }

    @GetMapping("/{productId}")
    public ProductResponse get(@PathVariable Long productId) {
        return productService.getActiveProduct(productId);
    }
}
