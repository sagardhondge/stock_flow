package com.stockflow.payments;

import com.stockflow.orders.OrderService;
import com.stockflow.orders.dto.OrderResponse;
import com.stockflow.payments.dto.DummyPaymentRequest;
import com.stockflow.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/orders")
@PreAuthorize("hasRole('CUSTOMER')")
public class DummyPaymentController {
    private final OrderService orderService;

    public DummyPaymentController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/{orderId}/dummy")
    public OrderResponse pay(@AuthenticationPrincipal AuthenticatedUser principal,
                             @PathVariable Long orderId,
                             @Valid @RequestBody DummyPaymentRequest request) {
        return orderService.processDummyPayment(principal, orderId, request.outcome(), request.method());
    }
}
