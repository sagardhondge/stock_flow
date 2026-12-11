package com.stockflow.auth.dto;

import java.util.List;

public record UserResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        String phone,
        List<String> roles,
        boolean enabled,
        boolean sellerApproved,
        boolean emailVerified) {
}
