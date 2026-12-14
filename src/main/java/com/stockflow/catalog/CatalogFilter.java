package com.stockflow.catalog;

import com.stockflow.catalog.entity.Product;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

record CatalogFilter(Long categoryId, String term, BigDecimal minimum, BigDecimal maximum, boolean inStock) {
    Specification<Product> specification() {
        return (product, query, cb) -> {
            var conditions = new ArrayList<Predicate>();
            var seller = product.join("seller");
            var category = product.join("category");
            conditions.add(cb.isTrue(product.get("active")));
            conditions.add(cb.isTrue(category.get("active")));
            conditions.add(cb.isTrue(seller.get("enabled")));
            conditions.add(cb.isTrue(seller.get("sellerApproved")));
            if (categoryId != null) conditions.add(cb.or(cb.equal(category.get("id"),categoryId), cb.equal(category.get("parentId"),categoryId)));
            if (minimum != null) conditions.add(cb.ge(product.get("price"),minimum));
            if (maximum != null) conditions.add(cb.le(product.get("price"),maximum));
            if (inStock) {
                var stock = product.join("inventory");
                conditions.add(cb.gt(stock.get("quantityOnHand"),stock.get("quantityReserved")));
            }
            if (term != null && !term.isBlank()) {
                String escaped = term.trim().toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_");
                String pattern = "%" + escaped + "%";
                conditions.add(cb.or(cb.like(cb.lower(product.get("name")),pattern,'!'),
                        cb.like(cb.lower(product.get("description")),pattern,'!')));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
