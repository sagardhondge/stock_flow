package com.stockflow.catalog.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record InventoryUpdateRequest(@NotNull @PositiveOrZero Integer quantityOnHand) {
}
