package com.stockflow.catalog;

import com.stockflow.catalog.dto.CategoryRequest;
import com.stockflow.catalog.dto.CategoryResponse;
import com.stockflow.catalog.entity.Category;
import com.stockflow.catalog.repository.CategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CategoryService {
    private final CategoryRepository categoryRepository;

    private final JdbcTemplate db;

    public CategoryService(CategoryRepository categoryRepository, JdbcTemplate db) {
        this.db = db;
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> activeCategories() {
        return categoryRepository.findByActiveTrueOrderByNameAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly=true)
    public List<CategoryResponse> allCategories() {
        return categoryRepository.findAll(org.springframework.data.domain.Sort.by("name")).stream().map(this::toResponse).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A category with this name already exists.");
        }
        Category category = new Category();
        apply(category, request);
        return toResponse(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = categoryRepository.lockById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        if ("General".equalsIgnoreCase(category.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "General is the permanent fallback category.");
        }
        String normalizedName = request.name().trim();
        if (!category.getName().equalsIgnoreCase(normalizedName)
                && categoryRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A category with this name already exists.");
        }
        apply(category, request);
        return toResponse(categoryRepository.save(category));
    }

    public record Removal(long generalId, int movedProducts, int promotedCategories) {}

    @Transactional
    public Removal delete(Long id) {
        // Taking the General row lock first serializes concurrent parent/child deletions.
        db.update("""
                INSERT INTO categories (name,description,active) VALUES ('General','Products awaiting categorization.',TRUE)
                ON DUPLICATE KEY UPDATE id=id
                """);
        long generalId = db.queryForObject("SELECT id FROM categories WHERE name='General'", Long.class);
        if (generalId == id) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "General is the permanent fallback category.");
        }
        Category source = categoryRepository.lockById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        // Preserve visibility if an older database already contains a hidden General category.
        db.update("""
                UPDATE products p JOIN categories c ON p.category_id=c.id
                SET p.active=FALSE WHERE c.id=? AND NOT c.active
                """, generalId);
        db.update("UPDATE categories SET name='General',active=TRUE,parent_id=NULL WHERE id=?", generalId);
        db.update("""
                INSERT INTO notifications(user_id,subject,body)
                SELECT DISTINCT seller_id, 'Listings moved to General', ?
                FROM products WHERE category_id=? AND NOT archived
                """, source.getName()+" was removed. Choose a new category in Seller studio.", id);
        int moved = db.update("""
                UPDATE products SET category_id=?,active=active AND ? WHERE category_id=?
                """, generalId,source.isActive(),id);
        int promoted = db.update("UPDATE categories SET parent_id=NULL WHERE parent_id=?",id);
        categoryRepository.delete(source);
        return new Removal(generalId,moved,promoted);
    }

    private void apply(Category category, CategoryRequest request) {
        if ("General".equalsIgnoreCase(request.name().trim()) && (!request.active() || request.parentId()!=null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"General must be an active top-level category.");
        }
        if (request.parentId() != null) {
            Category parent = categoryRepository.findByIdAndActiveTrue(request.parentId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an active parent category."));
            if (parent.getParentId() != null || parent.getId().equals(category.getId())
                    || (category.getId() != null && categoryRepository.existsByParentId(category.getId()))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a top-level parent category.");
            }
        }
        if (!request.active() && category.getId()!=null && categoryRepository.existsByParentIdAndActiveTrue(category.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Hide this category’s active subcategories first.");
        }
        category.setParentId(request.parentId());
        category.setName(request.name().trim());
        category.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        category.setActive(request.active());
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription(), category.isActive(), category.getParentId());
    }
}
