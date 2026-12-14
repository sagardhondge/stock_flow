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

public interface ProductRepository extends JpaRepository<Product, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Product> {
    @Modifying
    @Query("""
            UPDATE Product p SET p.category = :target
            WHERE p.seller.id = :sellerId AND p.category.id = :sourceId AND p.archived = false
              AND (:productId IS NULL OR p.id = :productId)
            """)
    int recategorize(Long sellerId, Long sourceId, Long productId, com.stockflow.catalog.entity.Category target);

    boolean existsBySku(String sku);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Page<Product> findAll(org.springframework.data.jpa.domain.Specification<Product> filter, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Optional<Product> findByIdAndActiveTrueAndSellerEnabledTrueAndSellerSellerApprovedTrue(Long id);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Page<Product> findBySellerIdAndArchivedFalse(Long sellerId, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "seller", "inventory"})
    Optional<Product> findByIdAndSellerIdAndArchivedFalse(Long id, Long sellerId);

    @Modifying
    @Query("UPDATE Product p SET p.active = false WHERE p.seller.id = :sellerId")
    int deactivateBySellerId(@Param("sellerId") Long sellerId);
}
