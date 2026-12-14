package com.stockflow.catalog;

import com.stockflow.catalog.dto.InventoryUpdateRequest;
import com.stockflow.catalog.dto.ProductRequest;
import com.stockflow.catalog.dto.ProductResponse;
import com.stockflow.catalog.dto.ProductStatusRequest;
import com.stockflow.catalog.dto.ProductImageResponse;
import com.stockflow.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/seller/products")
@PreAuthorize("hasRole('SELLER')")
public class SellerProductController {
    private final ProductService productService;
    private final ProductImageService productImageService;

    public SellerProductController(ProductService productService, ProductImageService productImageService) {
        this.productService = productService;
        this.productImageService = productImageService;
    }

    @GetMapping
    public Page<ProductResponse> list(@AuthenticationPrincipal AuthenticatedUser principal,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        return productService.sellerProducts(principal, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@AuthenticationPrincipal AuthenticatedUser principal,
                                  @Valid @RequestBody ProductRequest request) {
        return productService.create(principal, request);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@AuthenticationPrincipal AuthenticatedUser principal,@PathVariable Long productId) {
        productService.archive(principal,productId);
    }

    public record CategoryMove(@jakarta.validation.constraints.NotNull Long sourceId,
                               @jakarta.validation.constraints.NotNull Long targetId, Long productId, boolean allInCategory) {}

    @PatchMapping("/category")
    public int recategorize(@AuthenticationPrincipal AuthenticatedUser seller, @Valid @RequestBody CategoryMove request) {
        if (request.allInCategory() == (request.productId()!=null)) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Choose one listing or all your listings in this category.");
        }
        return productService.recategorize(seller,request.sourceId(),request.targetId(),request.productId());
    }

    @PutMapping("/{productId}")
    public ProductResponse update(@AuthenticationPrincipal AuthenticatedUser principal,
                                  @PathVariable Long productId,
                                  @Valid @RequestBody ProductRequest request) {
        return productService.update(principal, productId, request);
    }

    @PatchMapping("/{productId}/inventory")
    public ProductResponse updateInventory(@AuthenticationPrincipal AuthenticatedUser principal,
                                           @PathVariable Long productId,
                                           @Valid @RequestBody InventoryUpdateRequest request) {
        return productService.updateInventory(principal, productId, request.quantityOnHand());
    }

    @PatchMapping("/{productId}/status")
    public ProductResponse setActive(@AuthenticationPrincipal AuthenticatedUser principal,
                                     @PathVariable Long productId,
                                     @RequestBody ProductStatusRequest request) {
        return productService.setActive(principal, productId, request.active());
    }

    @PostMapping(value = "/{productId}/image", consumes = "multipart/form-data")
    public ProductImageResponse uploadImage(@AuthenticationPrincipal AuthenticatedUser principal,
                                             @PathVariable Long productId,
                                             @RequestPart("image") MultipartFile image) {
        return productImageService.upload(principal, productId, List.of(image));
    }

    @PostMapping(value = "/{productId}/images", consumes = "multipart/form-data")
    public ProductImageResponse uploadImages(@AuthenticationPrincipal AuthenticatedUser principal,
                                              @PathVariable Long productId,
                                              @RequestPart("images") List<MultipartFile> images) {
        return productImageService.upload(principal, productId, images);
    }
}
