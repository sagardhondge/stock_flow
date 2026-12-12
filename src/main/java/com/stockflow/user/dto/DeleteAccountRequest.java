package com.stockflow.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record DeleteAccountRequest(
        @NotBlank String currentPassword,
        @Pattern(regexp = "DELETE") String confirmation) {
}
