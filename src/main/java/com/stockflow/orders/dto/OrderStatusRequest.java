package com.stockflow.orders.dto;

import com.stockflow.orders.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(@NotNull OrderStatus status) {
}
