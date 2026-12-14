package com.stockflow.cart.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long productId,
        String sku,
        String productName,
        BigDecimal unitPrice,
        int quantity,
        int availableQuantity,
        BigDecimal lineTotal, BigDecimal listPrice) {
}
