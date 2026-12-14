package com.stockflow.security;

import java.util.List;

public record AuthenticatedUser(Long id, String email, List<String> roles, long credentialsVersion) {
    public AuthenticatedUser(Long id, String email, List<String> roles) {
        this(id,email,roles,0);
    }
}
