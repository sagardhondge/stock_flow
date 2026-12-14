package com.stockflow.catalog;

import com.stockflow.catalog.dto.CategoryRequest;
import com.stockflow.catalog.dto.CategoryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCategoryController {
    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @org.springframework.web.bind.annotation.GetMapping
    public java.util.List<CategoryResponse> list() { return categoryService.allCategories(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        return categoryService.create(request);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/{categoryId}")
    public CategoryService.Removal delete(@PathVariable Long categoryId) {
        return categoryService.delete(categoryId);
    }

    @PutMapping("/{categoryId}")
    public CategoryResponse update(@PathVariable Long categoryId, @Valid @RequestBody CategoryRequest request) {
        return categoryService.update(categoryId, request);
    }
}
