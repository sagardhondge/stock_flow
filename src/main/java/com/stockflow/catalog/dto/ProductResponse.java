package com.stockflow.catalog.dto;

import java.math.BigDecimal;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        BigDecimal price,
        boolean active,
        Long categoryId,
        String categoryName,
        Long sellerId,
        String sellerName,
        int availableQuantity) {
}
