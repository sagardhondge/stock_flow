package com.stockflow.cart;

import com.stockflow.cart.dto.CartItemResponse;
import com.stockflow.cart.dto.CartResponse;
import com.stockflow.cart.entity.CartItem;
import com.stockflow.cart.repository.CartItemRepository;
import com.stockflow.catalog.repository.InventoryRepository;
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
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public CartService(CartItemRepository cartItemRepository,
                       InventoryRepository inventoryRepository, UserRepository userRepository) {
        this.cartItemRepository = cartItemRepository;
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
        return changeQuantity(principal,productId,quantity,false);
    }

    @Transactional
    public CartResponse add(AuthenticatedUser principal, Long productId, int quantity) {
        return changeQuantity(principal,productId,quantity,true);
    }

    private CartResponse changeQuantity(AuthenticatedUser principal, Long productId,int quantity,boolean add) {
        var inventory = inventoryRepository.lockByProductId(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found."));
        var product = inventory.getProduct();
        if (!product.isActive() || !product.getCategory().isActive() || !product.getSeller().isEnabled()
                || !product.getSeller().isSellerApproved()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found.");
        }
        CartItem item = cartItemRepository.findByUserIdAndProductId(principal.id(), productId)
                .orElseGet(() -> {
                    CartItem newItem = new CartItem();
                    newItem.setUser(userRepository.findById(principal.id())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found.")));
                    newItem.setProduct(product);
                    return newItem;
                });
        long desired = (add ? (long)item.getQuantity() : 0) + quantity;
        if (desired > inventory.getQuantityOnHand()-inventory.getQuantityReserved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Requested quantity is not available.");
        }
        item.setQuantity((int)desired);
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
                item.getQuantity(), available, lineTotal, product.getListPrice());
    }
}
