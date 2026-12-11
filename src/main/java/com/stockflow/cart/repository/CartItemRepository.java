package com.stockflow.cart.repository;

import com.stockflow.cart.entity.CartItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    @EntityGraph(attributePaths = {"product", "product.category", "product.seller", "product.inventory"})
    List<CartItem> findByUserIdOrderByCreatedAtAsc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"product", "product.category", "product.seller", "product.inventory"})
    @Query("SELECT c FROM CartItem c WHERE c.user.id = :userId ORDER BY c.createdAt ASC")
    List<CartItem> lockByUserIdOrderByCreatedAtAsc(@Param("userId") Long userId);

    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

    void deleteByUserIdAndProductId(Long userId, Long productId);

    void deleteAllByUserId(Long userId);
}
