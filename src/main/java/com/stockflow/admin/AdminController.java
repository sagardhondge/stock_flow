package com.stockflow.admin;

import com.stockflow.admin.dto.AccountStatusRequest;
import com.stockflow.admin.dto.SellerApprovalRequest;
import com.stockflow.auth.dto.UserResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/sellers/pending")
    public List<UserResponse> pendingSellers() {
        return adminService.pendingSellers();
    }

    @PatchMapping("/sellers/{userId}/approval")
    public UserResponse setSellerApproval(@PathVariable Long userId,
                                          @Valid @RequestBody SellerApprovalRequest request) {
        return adminService.setSellerApproval(userId, request.approved());
    }

    @PatchMapping("/users/{userId}/status")
    public UserResponse setAccountEnabled(@PathVariable Long userId,
                                          @Valid @RequestBody AccountStatusRequest request) {
        return adminService.setAccountEnabled(userId, request.enabled());
    }
}
