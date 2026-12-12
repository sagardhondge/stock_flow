package com.stockflow.user;

import com.stockflow.auth.dto.UserResponse;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.dto.PasswordChangeRequest;
import com.stockflow.user.dto.ProfileUpdateRequest;
import com.stockflow.user.dto.EmailUpdateRequest;
import com.stockflow.user.dto.EmailUpdateResponse;
import com.stockflow.user.dto.DeleteAccountRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me")
public class UserAccountController {
    private final UserAccountService userAccountService;

    public UserAccountController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @PutMapping("/profile")
    public UserResponse updateProfile(@AuthenticationPrincipal AuthenticatedUser principal,
                                      @Valid @RequestBody ProfileUpdateRequest request) {
        return userAccountService.updateProfile(principal, request);
    }

    @PatchMapping("/email")
    public EmailUpdateResponse updateEmail(@AuthenticationPrincipal AuthenticatedUser principal,
                                           @Valid @RequestBody EmailUpdateRequest request) {
        return userAccountService.updateEmail(principal, request);
    }

    @PatchMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AuthenticatedUser principal,
                               @Valid @RequestBody PasswordChangeRequest request) {
        userAccountService.changePassword(principal, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal AuthenticatedUser principal,
                              @Valid @RequestBody DeleteAccountRequest request) {
        userAccountService.deleteAccount(principal, request);
    }
}
