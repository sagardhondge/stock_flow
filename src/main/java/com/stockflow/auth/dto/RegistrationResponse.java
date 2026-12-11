package com.stockflow.auth.dto;

public record RegistrationResponse(String message, String email, String verificationToken) {
}
