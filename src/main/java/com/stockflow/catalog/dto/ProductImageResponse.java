package com.stockflow.catalog.dto;

import java.util.List;

public record ProductImageResponse(Long productId, List<String> imageUrls) {
}
