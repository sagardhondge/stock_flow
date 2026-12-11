package com.stockflow.user.dto;

public record EmailUpdateResponse(String email, boolean emailVerified, String verificationToken) {
}
