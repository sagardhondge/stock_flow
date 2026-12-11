package com.stockflow.cart;

import com.stockflow.cart.dto.CartItemResponse;
import com.stockflow.cart.dto.CartResponse;
import com.stockflow.cart.entity.CartItem;
import com.stockflow.cart.repository.CartItemRepository;
import com.stockflow.catalog.repository.InventoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public CartService(CartItemRepository cartItemRepository, ProductRepository productRepository,
                       InventoryRepository inventoryRepository, UserRepository userRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(AuthenticatedUser principal) {
        List<CartItemResponse> items = cartItemRepository.findByUserIdOrderByCreatedAtAsc(principal.id()).stream()
                .map(this::toResponse).toList();
        BigDecimal total = items.stream().map(CartItemResponse::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(items, total);
    }

    @Transactional
    public CartResponse setQuantity(AuthenticatedUser principal, Long productId, int quantity) {
        var product = productRepository.findByIdAndActiveTrueAndSellerEnabledTrueAndSellerSellerApprovedTrue(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        var inventory = inventoryRepository.lockByProductId(productId)
                .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
        int available = inventory.getQuantityOnHand() - inventory.getQuantityReserved();
        if (quantity > available) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested quantity is not available.");
        }
        CartItem item = cartItemRepository.findByUserIdAndProductId(principal.id(), productId)
                .orElseGet(() -> {
                    CartItem newItem = new CartItem();
                    newItem.setUser(userRepository.findById(principal.id())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found.")));
                    newItem.setProduct(product);
                    return newItem;
                });
        item.setQuantity(quantity);
        cartItemRepository.save(item);
        return getCart(principal);
    }

    @Transactional
    public void remove(AuthenticatedUser principal, Long productId) {
        cartItemRepository.deleteByUserIdAndProductId(principal.id(), productId);
    }

    @Transactional
    public void clear(AuthenticatedUser principal) {
        cartItemRepository.deleteAllByUserId(principal.id());
    }

    private CartItemResponse toResponse(CartItem item) {
        var product = item.getProduct();
        var inventory = product.getInventory();
        if (inventory == null) {
            inventory = inventoryRepository.findByProductId(product.getId()).orElse(null);
        }
        int available = inventory == null ? 0 : inventory.getQuantityOnHand() - inventory.getQuantityReserved();
        BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(product.getId(), product.getSku(), product.getName(), product.getPrice(),
                item.getQuantity(), available, lineTotal);
    }
}
