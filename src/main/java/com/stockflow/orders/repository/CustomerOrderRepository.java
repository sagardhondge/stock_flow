package com.stockflow.orders.repository;

import com.stockflow.orders.entity.CustomerOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    Page<CustomerOrder> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    Page<CustomerOrder> findBySellerIdOrderByCreatedAtDesc(Long sellerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    Optional<CustomerOrder> findByIdAndCustomerId(Long id, Long customerId);

    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    Optional<CustomerOrder> findByIdAndSellerId(Long id, Long sellerId);
}
