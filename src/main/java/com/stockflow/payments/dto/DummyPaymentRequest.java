package com.stockflow.payments.dto;

import jakarta.validation.constraints.NotNull;

public record DummyPaymentRequest(@NotNull DummyPaymentOutcome outcome) {
}
