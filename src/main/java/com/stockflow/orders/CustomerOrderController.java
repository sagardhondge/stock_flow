package com.stockflow.orders;

import com.stockflow.orders.dto.CheckoutRequest;
import com.stockflow.orders.dto.BuyNowRequest;
import com.stockflow.orders.dto.OrderResponse;
import com.stockflow.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.DeleteMapping;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerOrderController {
    private final OrderService orderService;

    public CustomerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<OrderResponse> checkout(@AuthenticationPrincipal AuthenticatedUser principal,
                                        @Valid @RequestBody CheckoutRequest request) {
        return orderService.checkout(principal, request.addressId());
    }

    @PostMapping("/buy-now")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse buyNow(@AuthenticationPrincipal AuthenticatedUser principal,
                                @Valid @RequestBody BuyNowRequest request) {
        return orderService.buyNow(principal, request.productId(), request.quantity(), request.addressId());
    }

    @GetMapping
    public Page<OrderResponse> history(@AuthenticationPrincipal AuthenticatedUser principal,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return orderService.customerOrders(principal, page, size);
    }

    @GetMapping("/{orderId}")
    public OrderResponse detail(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long orderId) {
        return orderService.customerOrder(principal, orderId);
    }

    @DeleteMapping("/{orderId}")
    public OrderResponse cancel(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long orderId) {
        return orderService.cancelCustomerOrder(principal, orderId);
    }
}
