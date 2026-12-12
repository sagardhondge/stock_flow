package com.stockflow.orders.dto;

import com.stockflow.orders.entity.OrderStatus;
import com.stockflow.payments.entity.PaymentStatus;
import com.stockflow.payments.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(Long id, String orderNumber, Long customerId, Long sellerId,
                            OrderStatus status, PaymentStatus paymentStatus, PaymentMethod paymentMethod, String paymentReference,
                            BigDecimal totalAmount, ShippingAddressResponse shippingAddress,
                            List<OrderItemResponse> items, LocalDateTime createdAt) {
}
