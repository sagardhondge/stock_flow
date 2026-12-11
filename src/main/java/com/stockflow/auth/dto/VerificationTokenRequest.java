package com.stockflow.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record VerificationTokenRequest(@NotBlank String verificationToken) {
}
