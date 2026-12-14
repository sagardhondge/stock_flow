package com.stockflow.user;

import com.stockflow.auth.dto.UserResponse;
import com.stockflow.auth.EmailVerificationService;
import com.stockflow.auth.repository.EmailVerificationTokenRepository;
import com.stockflow.cart.repository.CartItemRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.dto.PasswordChangeRequest;
import com.stockflow.user.dto.ProfileUpdateRequest;
import com.stockflow.user.dto.EmailUpdateRequest;
import com.stockflow.user.dto.EmailUpdateResponse;
import com.stockflow.user.dto.DeleteAccountRequest;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.AddressRepository;
import com.stockflow.user.repository.RefreshTokenRepository;
import com.stockflow.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Service
public class UserAccountService {
    private final org.springframework.jdbc.core.JdbcTemplate db;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;
    private final com.stockflow.auth.AccountMail mail;
    private final AddressRepository addressRepository;
    private final CartItemRepository cartItemRepository;
    private final EmailVerificationTokenRepository verificationTokenRepository;
    private final ProductRepository productRepository;

    public UserAccountService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                              PasswordEncoder passwordEncoder, EmailVerificationService emailVerificationService,
                              com.stockflow.auth.AccountMail mail,
                              AddressRepository addressRepository, CartItemRepository cartItemRepository,
                              EmailVerificationTokenRepository verificationTokenRepository, ProductRepository productRepository, org.springframework.jdbc.core.JdbcTemplate db) {
        this.db = db;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailVerificationService = emailVerificationService;
        this.mail = mail;
        this.addressRepository = addressRepository;
        this.cartItemRepository = cartItemRepository;
        this.verificationTokenRepository = verificationTokenRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public UserResponse updateProfile(AuthenticatedUser principal, ProfileUpdateRequest request) {
        User user = findUser(principal.id());
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public EmailUpdateResponse updateEmail(AuthenticatedUser principal, EmailUpdateRequest request) {
        User user = findUser(principal.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        String newEmail = request.newEmail().trim().toLowerCase(Locale.ROOT);
        if (newEmail.equals(user.getEmail())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New email matches the current email.");
        }
        if (userRepository.existsByEmail(newEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        invalidateRecovery(user);
        user.setEmail(newEmail);
        user.setEmailVerified(false);
        userRepository.save(user);
        String verificationToken = emailVerificationService.issueToken(user);
        List<com.stockflow.user.entity.RefreshToken> activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        activeTokens.forEach(token -> token.setRevoked(true));
        refreshTokenRepository.saveAll(activeTokens);
        return new EmailUpdateResponse(newEmail, false, mail.localTokens() ? verificationToken : null);
    }

    @Transactional
    public void changePassword(AuthenticatedUser principal, PasswordChangeRequest request) {
        User user = findUser(principal.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at most 72 UTF-8 bytes.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must differ from the current password.");
        }
        invalidateRecovery(user);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        List<com.stockflow.user.entity.RefreshToken> activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        activeTokens.forEach(token -> token.setRevoked(true));
        refreshTokenRepository.saveAll(activeTokens);
    }

    @Transactional
    public void deleteAccount(AuthenticatedUser principal, DeleteAccountRequest request) {
        User user = findUser(principal.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (!"DELETE".equals(request.confirmation())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Type DELETE to confirm account deletion.");
        }

        invalidateRecovery(user);
        db.update("DELETE FROM notifications WHERE user_id=?",user.getId());
        addressRepository.deleteByUserId(user.getId());
        cartItemRepository.deleteAllByUserId(user.getId());
        refreshTokenRepository.deleteByUserId(user.getId());
        verificationTokenRepository.deleteByUserId(user.getId());
        productRepository.deactivateBySellerId(user.getId());

        user.setEnabled(false);
        user.setSellerApproved(false);
        user.setEmailVerified(false);
        user.setEmail("deleted-" + user.getId() + "@account.invalid");
        user.setFirstName("Deleted");
        user.setLastName("Account");
        user.setPhone(null);
        user.setPasswordHash(passwordEncoder.encode(java.util.UUID.randomUUID().toString()));
        user.getRoles().clear();
        userRepository.save(user);
    }

    private void invalidateRecovery(User user) {
        db.update("DELETE FROM account_mail WHERE user_id=?",user.getId());
        db.update("DELETE FROM password_resets WHERE user_id=?",user.getId());
        user.setCredentialsVersion(user.getCredentialsVersion()+1);
    }

    private User findUser(Long id) {
        return userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private UserResponse toResponse(User user) {
        List<String> roles = user.getRoles().stream().map(role -> role.getName().name()).sorted().toList();
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhone(),
                roles, user.isEnabled(), user.isSellerApproved(), user.isEmailVerified());
    }
}
