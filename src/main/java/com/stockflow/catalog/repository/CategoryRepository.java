package com.stockflow.catalog.repository;

import com.stockflow.catalog.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT c FROM Category c WHERE c.id=:id")
    Optional<Category> lockById(Long id);

    List<Category> findByActiveTrueOrderByNameAsc();

    Optional<Category> findByIdAndActiveTrue(Long id);

    boolean existsByParentIdAndActiveTrue(Long parentId);

    boolean existsByParentId(Long parentId);

    boolean existsByNameIgnoreCase(String name);
}
