package com.stockflow.orders;

import com.stockflow.orders.dto.OrderResponse;
import com.stockflow.orders.dto.OrderStatusRequest;
import com.stockflow.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/seller/orders")
@PreAuthorize("hasRole('SELLER')")
public class SellerOrderController {
    private final OrderService orderService;

    public SellerOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public Page<OrderResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        return orderService.sellerOrders(principal, page, size);
    }

    public record Shipment(@jakarta.validation.constraints.Positive int shippedQuantity) {}

    @PatchMapping("/{orderId}/items/{productId}/shipment")
    public OrderResponse ship(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long orderId,
                              @PathVariable Long productId, @Valid @RequestBody Shipment request) {
        return orderService.shipItem(principal, orderId, productId, request.shippedQuantity());
    }

    @PatchMapping("/{orderId}/status")
    public OrderResponse updateStatus(@AuthenticationPrincipal AuthenticatedUser principal,
                                      @PathVariable Long orderId,
                                      @Valid @RequestBody OrderStatusRequest request) {
        return orderService.updateSellerStatus(principal, orderId, request.status());
    }
}
