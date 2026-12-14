package com.stockflow.catalog.dto;

public record CategoryResponse(Long id, String name, String description, boolean active, Long parentId) {
}
