package com.stockflow.user;

import com.stockflow.auth.dto.UserResponse;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.dto.PasswordChangeRequest;
import com.stockflow.user.dto.ProfileUpdateRequest;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.RefreshTokenRepository;
import com.stockflow.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class UserAccountService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAccountService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                              PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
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
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        List<com.stockflow.user.entity.RefreshToken> activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(user.getId());
        activeTokens.forEach(token -> token.setRevoked(true));
        refreshTokenRepository.saveAll(activeTokens);
    }

    private User findUser(Long id) {
        return userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private UserResponse toResponse(User user) {
        List<String> roles = user.getRoles().stream().map(role -> role.getName().name()).sorted().toList();
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhone(),
                roles, user.isEnabled(), user.isSellerApproved());
    }
}
