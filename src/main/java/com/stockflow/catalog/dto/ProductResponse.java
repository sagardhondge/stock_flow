package com.stockflow.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductResponse(
        Long id,
        String sku,
        String name,
        String description,
        String imageUrl,
        List<String> imageUrls,
        BigDecimal price,
        boolean active,
        Long categoryId,
        String categoryName,
        Long sellerId,
        String sellerName,
        int availableQuantity, BigDecimal listPrice, int quantityOnHand, int quantityReserved) {
}
