package com.stockflow.auth;

import com.stockflow.auth.dto.AuthResponse;
import com.stockflow.auth.dto.LoginRequest;
import com.stockflow.auth.dto.RegistrationResponse;
import com.stockflow.auth.dto.RegisterRequest;
import com.stockflow.auth.dto.RegistrationAccountType;
import com.stockflow.auth.dto.UserResponse;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.security.JwtTokenService;
import com.stockflow.user.entity.RefreshToken;
import com.stockflow.user.entity.RoleName;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.RefreshTokenRepository;
import com.stockflow.user.repository.RoleRepository;
import com.stockflow.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
public class AuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final EmailVerificationService emailVerificationService;
    private final com.stockflow.auth.AccountMail mail;
    private final long refreshTokenDays;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            EmailVerificationService emailVerificationService,
            com.stockflow.auth.AccountMail mail,
            @Value("${app.security.jwt.refresh-token-days:30}") long refreshTokenDays) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.emailVerificationService = emailVerificationService;
        this.mail = mail;
        this.refreshTokenDays = refreshTokenDays;
    }

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 UTF-8 bytes.");
        }

        RoleName roleName = request.accountType() == RegistrationAccountType.SELLER
                ? RoleName.ROLE_SELLER : RoleName.ROLE_CUSTOMER;
        var role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException("Required account role is missing: " + roleName));

        User user = new User();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setEmailVerified(false);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setSellerApproved(roleName != RoleName.ROLE_SELLER);
        user.getRoles().add(role);
        if (roleName == RoleName.ROLE_SELLER) {
            var customerRole = roleRepository.findByName(RoleName.ROLE_CUSTOMER)
                    .orElseThrow(() -> new IllegalStateException("Required account role is missing: ROLE_CUSTOMER"));
            user.getRoles().add(customerRole);
        }
        userRepository.save(user);
        String verificationToken = emailVerificationService.issueToken(user);
        return new RegistrationResponse(mail.enabled() ? "Account created. Check your inbox for a verification link." : "Account created. Verify your email before signing in.", email,
                mail.localTokens() ? verificationToken : null);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = authenticate(request);
        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Verify your email before logging in.");
        }
        return issueTokens(user);
    }

    private User authenticate(LoginRequest request) {
        String email = normalizeEmail(request.email());
        return userRepository.findByEmailWithRoles(email)
                .filter(candidate -> candidate.isEnabled() && passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));
    }

    @Transactional
    public RegistrationResponse renewVerification(LoginRequest request) {
        User user = authenticate(request);
        if (user.isEmailVerified()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already verified.");
        String token = emailVerificationService.issueToken(user);
        return new RegistrationResponse("Check your inbox for a verification link.",user.getEmail(),mail.localTokens()?token:null);
    }

    @Transactional
    public void verifyEmail(String verificationToken) {
        emailVerificationService.verify(verificationToken);
    }

    @Transactional
    public AuthResponse refresh(String suppliedToken) {
        String hash = hashRefreshToken(suppliedToken);
        RefreshToken current = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token."));
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (current.isRevoked() || !current.getExpiresAt().isAfter(now)
                || !current.getUser().isEnabled() || !current.getUser().isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token.");
        }

        current.setRevoked(true);
        refreshTokenRepository.save(current);
        User user = userRepository.findByEmailWithRoles(current.getUser().getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account is unavailable."));
        return issueTokens(user);
    }

    @Transactional
    public void logout(String suppliedToken) {
        refreshTokenRepository.findByTokenHash(hashRefreshToken(suppliedToken))
                .filter(token -> !token.isRevoked())
                .ifPresent(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                });
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        return toUserResponse(user);
    }

    private AuthResponse issueTokens(User user) {
        List<String> roles = user.getRoles().stream().map(role -> role.getName().name()).sorted().toList();
        AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getEmail(), roles,user.getCredentialsVersion());
        String rawRefreshToken = createRefreshToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hashRefreshToken(rawRefreshToken));
        refreshToken.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusDays(refreshTokenDays));
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse("Bearer", jwtTokenService.createAccessToken(principal),
                jwtTokenService.getAccessTokenLifetimeSeconds(), rawRefreshToken, toUserResponse(user));
    }

    private UserResponse toUserResponse(User user) {
        List<String> roles = user.getRoles().stream().map(role -> role.getName().name()).sorted().toList();
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhone(),
                roles, user.isEnabled(), user.isSellerApproved(), user.isEmailVerified());
    }

    private String createRefreshToken() {
        byte[] randomBytes = new byte[48];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    private String hashRefreshToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not hash refresh token.", exception);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
