package com.stockflow.orders.dto;

import java.math.BigDecimal;

public record OrderItemResponse(Long productId, String sku, String productName, BigDecimal unitPrice,
                                int quantity, BigDecimal lineTotal, BigDecimal listPrice, int shippedQuantity) {
}
