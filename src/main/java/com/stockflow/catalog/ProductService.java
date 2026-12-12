package com.stockflow.catalog;

import com.stockflow.catalog.dto.ProductRequest;
import com.stockflow.catalog.dto.ProductResponse;
import com.stockflow.catalog.entity.Inventory;
import com.stockflow.catalog.entity.Product;
import com.stockflow.catalog.entity.ProductImage;
import com.stockflow.catalog.repository.CategoryRepository;
import com.stockflow.catalog.repository.InventoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;


@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          InventoryRepository inventoryRepository,
                          UserRepository userRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> browse(Long categoryId, String search, int page, int size) {
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        return productRepository.searchActiveProducts(categoryId, normalizedSearch, pageRequest(page, size))
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse getActiveProduct(Long productId) {
        Product product = productRepository.findByIdAndActiveTrueAndSellerEnabledTrueAndSellerSellerApprovedTrue(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> sellerProducts(AuthenticatedUser principal, int page, int size) {
        return productRepository.findBySellerId(principal.id(), pageRequest(page, size)).map(this::toResponse);
    }

    @Transactional
    public ProductResponse create(AuthenticatedUser principal, ProductRequest request) {
        User seller = approvedSeller(principal.id());
        Product product = new Product();
        product.setSeller(seller);
        apply(product, request, true);
        productRepository.save(product);

        Inventory inventory = new Inventory();
        inventory.setProduct(product);
        inventory.setQuantityOnHand(request.quantityOnHand());
        inventory.setQuantityReserved(0);
        inventoryRepository.save(inventory);
        product.setInventory(inventory);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse update(AuthenticatedUser principal, Long productId, ProductRequest request) {
        approvedSeller(principal.id());
        Product product = findSellerProduct(principal.id(), productId);
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
        apply(product, request, false);
        if (request.quantityOnHand() < inventory.getQuantityReserved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Quantity cannot be lower than already reserved stock.");
        }
        inventory.setQuantityOnHand(request.quantityOnHand());
        productRepository.save(product);
        inventoryRepository.save(inventory);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse updateInventory(AuthenticatedUser principal, Long productId, int quantityOnHand) {
        approvedSeller(principal.id());
        Product product = findSellerProduct(principal.id(), productId);
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
        if (quantityOnHand < inventory.getQuantityReserved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Quantity cannot be lower than already reserved stock.");
        }
        inventory.setQuantityOnHand(quantityOnHand);
        inventoryRepository.save(inventory);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse setActive(AuthenticatedUser principal, Long productId, boolean active) {
        approvedSeller(principal.id());
        Product product = findSellerProduct(principal.id(), productId);
        product.setActive(active);
        return toResponse(productRepository.save(product));
    }

    private void apply(Product product, ProductRequest request, boolean creating) {
        var category = categoryRepository.findByIdAndActiveTrue(request.categoryId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Active category not found."));
        String sku = request.sku().trim();
        if (creating || !sku.equals(product.getSku())) {
            if (productRepository.existsBySku(sku)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A product with this SKU already exists.");
            }
        }
        product.setCategory(category);
        product.setSku(sku);
        product.setName(request.name().trim());
        product.setDescription(request.description() == null || request.description().isBlank()
                ? null : request.description().trim());
        product.setPrice(request.price());
        product.setActive(request.active());
    }

    private User approvedSeller(Long sellerId) {
        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seller account not found."));
        if (!seller.isEnabled() || !seller.isSellerApproved()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seller account is not approved.");
        }
        return seller;
    }

    private Product findSellerProduct(Long sellerId, Long productId) {
        return productRepository.findByIdAndSellerId(productId, sellerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private ProductResponse toResponse(Product product) {
        Inventory inventory = product.getInventory();
        if (inventory == null) {
            inventory = inventoryRepository.findByProductId(product.getId()).orElse(null);
        }
        int available = inventory == null ? 0 : inventory.getQuantityOnHand() - inventory.getQuantityReserved();
        String sellerName = product.getSeller().getFirstName() + " " + product.getSeller().getLastName();
        var imageUrls = product.getImages().stream()
                .sorted(java.util.Comparator.comparingInt(ProductImage::getDisplayOrder))
                .map(ProductImage::getImageUrl).toList();
        if (imageUrls.isEmpty() && product.getImageUrl() != null) {
            imageUrls = java.util.List.of(product.getImageUrl());
        }
        return new ProductResponse(product.getId(), product.getSku(), product.getName(), product.getDescription(), product.getImageUrl(), imageUrls,
                product.getPrice(), product.isActive(), product.getCategory().getId(), product.getCategory().getName(),
                product.getSeller().getId(), sellerName, available);
    }
}
