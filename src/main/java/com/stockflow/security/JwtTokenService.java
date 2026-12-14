package com.stockflow.security;

import tools.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
public class JwtTokenService {
    private static final String HMAC_SHA_256 = "HmacSHA256";
    private static final String JWT_HEADER = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private final ObjectMapper objectMapper;
    private final String configuredSecret;
    private final long accessTokenMinutes;
    private byte[] secretBytes;

    public JwtTokenService(
            ObjectMapper objectMapper,
            @Value("${app.security.jwt.secret:}") String configuredSecret,
            @Value("${app.security.jwt.access-token-minutes:15}") long accessTokenMinutes) {
        this.objectMapper = objectMapper;
        this.configuredSecret = configuredSecret;
        this.accessTokenMinutes = accessTokenMinutes;
    }

    @PostConstruct
    void validateConfiguration() {
        secretBytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException(
                    "Set STOCKFLOW_JWT_SECRET to a random secret containing at least 32 bytes.");
        }
        if (accessTokenMinutes < 1) {
            throw new IllegalStateException("JWT access token lifetime must be at least one minute.");
        }
    }

    public String createAccessToken(AuthenticatedUser user) {
        long issuedAt = Instant.now().getEpochSecond();
        long expiresAt = Instant.now().plusSeconds(accessTokenMinutes * 60).getEpochSecond();
        Map<String, Object> claims = Map.of(
                "iss", "stockflow",
                "sub", user.email(),
                "uid", user.id(),
                "roles", user.roles(),
                "version", user.credentialsVersion(),
                "iat", issuedAt,
                "exp", expiresAt);
        try {
            String header = encode(objectMapper.writeValueAsBytes(objectMapper.readTree(JWT_HEADER)));
            String payload = encode(objectMapper.writeValueAsBytes(claims));
            String content = header + "." + payload;
            return content + "." + encode(sign(content));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create access token.", exception);
        }
    }

    public AuthenticatedUser validateAccessToken(String token) {
        try {
            String[] parts = token.split("\\.", -1);
            if (parts.length != 3) {
                throw new IllegalArgumentException("Malformed token.");
            }
            byte[] suppliedSignature = Base64.getUrlDecoder().decode(parts[2]);
            byte[] expectedSignature = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(expectedSignature, suppliedSignature)) {
                throw new IllegalArgumentException("Invalid token signature.");
            }

            var header = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
            var claims = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            long now = Instant.now().getEpochSecond();
            var roleClaims = claims.path("roles");
            if (!"HS256".equals(header.path("alg").asText())
                    || !"JWT".equals(header.path("typ").asText())
                    || !"stockflow".equals(claims.path("iss").asText())
                    || claims.path("exp").asLong(0) <= now
                    || claims.path("iat").asLong(Long.MAX_VALUE) > now + 60
                    || claims.path("uid").asLong(0) <= 0
                    || claims.path("sub").asText().isBlank()
                    || !roleClaims.isArray()) {
                throw new IllegalArgumentException("Expired or invalid token.");
            }
            List<String> roles = new java.util.ArrayList<>();
            for (var role : roleClaims) {
                if (!role.isTextual() || !role.asText().matches("ROLE_[A-Z]+")) {
                    throw new IllegalArgumentException("Invalid role claim.");
                }
                roles.add(role.asText());
            }

            return new AuthenticatedUser(claims.path("uid").asLong(), claims.path("sub").asText(), List.copyOf(roles),claims.path("version").asLong(0));
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Malformed token.", exception);
        }
    }

    public long getAccessTokenLifetimeSeconds() {
        return accessTokenMinutes * 60;
    }

    private byte[] sign(String value) throws Exception {
        Mac mac = Mac.getInstance(HMAC_SHA_256);
        mac.init(new SecretKeySpec(secretBytes, HMAC_SHA_256));
        return mac.doFinal(value.getBytes(StandardCharsets.US_ASCII));
    }

    private String encode(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
}
