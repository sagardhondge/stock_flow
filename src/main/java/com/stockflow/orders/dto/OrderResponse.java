package com.stockflow.orders.dto;

import com.stockflow.orders.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(Long id, String orderNumber, Long customerId, Long sellerId,
                            OrderStatus status, BigDecimal totalAmount, ShippingAddressResponse shippingAddress,
                            List<OrderItemResponse> items, LocalDateTime createdAt) {
}
