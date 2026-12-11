package com.stockflow.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailUpdateRequest(
        @NotBlank @Email @Size(max = 150) String newEmail,
        @NotBlank String currentPassword) {
}
