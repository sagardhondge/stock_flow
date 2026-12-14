package com.stockflow.catalog;

import com.stockflow.catalog.dto.ProductImageResponse;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class ProductImageService {
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductImageStorageService imageStorageService;

    public ProductImageService(ProductRepository productRepository, UserRepository userRepository,
                               ProductImageStorageService imageStorageService) {
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.imageStorageService = imageStorageService;
    }

    @Transactional
    public ProductImageResponse upload(AuthenticatedUser principal, Long productId, List<MultipartFile> images) {
        var seller = userRepository.findById(principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seller account not found."));
        if (!seller.isEnabled() || !seller.isSellerApproved()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seller account is not approved.");
        }
        var product = productRepository.findByIdAndSellerIdAndArchivedFalse(productId, principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        if (images == null || images.isEmpty() || images.size() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose between 1 and 5 product images.");
        }
        int existingImages = product.getImages().size();
        if (existingImages + images.size() > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A product can have up to 5 images.");
        }
        List<String> imageUrls = new ArrayList<>();
        for (MultipartFile image : images) {
            String imageUrl = imageStorageService.store(image);
            product.getImages().add(new com.stockflow.catalog.entity.ProductImage(product, imageUrl, existingImages + imageUrls.size()));
            imageUrls.add(imageUrl);
        }
        if (product.getImageUrl() == null) {
            product.setImageUrl(imageUrls.getFirst());
        }
        productRepository.save(product);
        return new ProductImageResponse(productId, List.copyOf(imageUrls));
    }
}
