package com.stockflow.catalog.repository;

import com.stockflow.catalog.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    boolean existsBySku(String sku);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    @Query("""
            SELECT p FROM Product p
            WHERE p.active = true AND p.category.active = true AND p.seller.enabled = true AND p.seller.sellerApproved = true
              AND (:categoryId IS NULL OR p.category.id = :categoryId)
              AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.description) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Product> searchActiveProducts(@Param("categoryId") Long categoryId,
                                       @Param("search") String search,
                                       Pageable pageable);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Optional<Product> findByIdAndActiveTrueAndSellerEnabledTrueAndSellerSellerApprovedTrue(Long id);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Page<Product> findBySellerId(Long sellerId, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Optional<Product> findByIdAndSellerId(Long id, Long sellerId);

    @Modifying
    @Query("UPDATE Product p SET p.active = false WHERE p.seller.id = :sellerId")
    int deactivateBySellerId(@Param("sellerId") Long sellerId);
}
