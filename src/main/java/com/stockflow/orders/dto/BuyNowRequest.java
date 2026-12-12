package com.stockflow.orders.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BuyNowRequest(
        @NotNull Long productId,
        @Positive int quantity,
        @NotNull Long addressId) {
}
