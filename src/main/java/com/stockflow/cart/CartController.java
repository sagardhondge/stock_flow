package com.stockflow.cart;

import com.stockflow.cart.dto.CartItemRequest;
import com.stockflow.cart.dto.CartResponse;
import com.stockflow.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal AuthenticatedUser principal) {
        return cartService.getCart(principal);
    }

    @org.springframework.web.bind.annotation.PostMapping("/items/{productId}")
    public CartResponse add(@AuthenticationPrincipal AuthenticatedUser principal,@PathVariable Long productId,
                            @Valid @RequestBody CartItemRequest request) {
        return cartService.add(principal,productId,request.quantity());
    }

    @PutMapping("/items/{productId}")
    public CartResponse setQuantity(@AuthenticationPrincipal AuthenticatedUser principal,
                                    @PathVariable Long productId,
                                    @Valid @RequestBody CartItemRequest request) {
        return cartService.setQuantity(principal, productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal AuthenticatedUser principal, @PathVariable Long productId) {
        cartService.remove(principal, productId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@AuthenticationPrincipal AuthenticatedUser principal) {
        cartService.clear(principal);
    }
}
