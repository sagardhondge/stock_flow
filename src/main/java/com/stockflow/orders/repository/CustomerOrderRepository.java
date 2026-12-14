package com.stockflow.orders.repository;

import com.stockflow.orders.entity.CustomerOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    @EntityGraph(attributePaths = {"customer", "seller"})
    Page<CustomerOrder> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "seller"})
    Page<CustomerOrder> findBySellerIdOrderByCreatedAtDesc(Long sellerId, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    Optional<CustomerOrder> findByIdAndCustomerId(Long id, Long customerId);

    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    Optional<CustomerOrder> findByIdAndSellerId(Long id, Long sellerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> lockOrder(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    @Query("SELECT o FROM CustomerOrder o WHERE o.id = :orderId AND o.seller.id = :sellerId")
    Optional<CustomerOrder> lockByIdAndSellerId(@Param("orderId") Long orderId, @Param("sellerId") Long sellerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"customer", "seller", "items", "items.product"})
    @Query("SELECT o FROM CustomerOrder o WHERE o.id = :orderId AND o.customer.id = :customerId")
    Optional<CustomerOrder> lockByIdAndCustomerId(@Param("orderId") Long orderId, @Param("customerId") Long customerId);
}
