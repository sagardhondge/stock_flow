package com.stockflow.cart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record CartItemRequest(@Min(1) @Max(1000) int quantity) {
}
