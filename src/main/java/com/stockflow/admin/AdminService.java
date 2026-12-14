package com.stockflow.admin;

import com.stockflow.auth.dto.UserResponse;
import com.stockflow.user.entity.RoleName;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.RefreshTokenRepository;
import com.stockflow.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    public AdminService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> pendingSellers() {
        return userRepository.findPendingSellers(RoleName.ROLE_SELLER).stream().map(this::toResponse).toList();
    }

    @Transactional
    public UserResponse setSellerApproval(Long userId, boolean approved) {
        User user = findUser(userId);
        if (user.getRoles().stream().noneMatch(role -> role.getName() == RoleName.ROLE_SELLER)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Account is not registered as a seller.");
        }
        user.setSellerApproved(approved);
        user.setSellerReviewed(true);
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse setAccountEnabled(Long userId, boolean enabled) {
        User user = findUser(userId);
        if (!enabled && user.isEnabled()) user.setCredentialsVersion(user.getCredentialsVersion()+1);
        user.setEnabled(enabled);
        userRepository.save(user);
        if (!enabled) {
            var activeTokens = refreshTokenRepository.findByUserIdAndRevokedFalse(userId);
            activeTokens.forEach(token -> token.setRevoked(true));
            refreshTokenRepository.saveAll(activeTokens);
        }
        return toResponse(user);
    }

    private User findUser(Long userId) {
        return userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
    }

    private UserResponse toResponse(User user) {
        List<String> roles = user.getRoles().stream().map(role -> role.getName().name()).sorted().toList();
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getPhone(),
                roles, user.isEnabled(), user.isSellerApproved(), user.isEmailVerified());
    }
}
