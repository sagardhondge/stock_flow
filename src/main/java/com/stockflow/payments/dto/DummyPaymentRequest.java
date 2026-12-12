package com.stockflow.payments.dto;

import jakarta.validation.constraints.NotNull;
import com.stockflow.payments.entity.PaymentMethod;

public record DummyPaymentRequest(@NotNull DummyPaymentOutcome outcome, @NotNull PaymentMethod method) {
}
