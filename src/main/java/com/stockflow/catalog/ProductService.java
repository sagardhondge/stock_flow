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
    private final com.stockflow.ops.MarketplaceEvents events;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          InventoryRepository inventoryRepository,
                          UserRepository userRepository, com.stockflow.ops.MarketplaceEvents events) {
        this.events = events;
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> browse(Long categoryId, String search, int page, int size, java.math.BigDecimal min, java.math.BigDecimal max, boolean inStock, String sort) {
        if ((min != null && min.signum() < 0) || (max != null && max.signum() < 0)
                || (min != null && max != null && min.compareTo(max)>0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Enter a valid price range.");
        }
        Sort ordering = switch (sort) {
            case "price,asc" -> Sort.by("price");
            case "price,desc" -> Sort.by("price").descending();
            default -> Sort.by("createdAt").descending();
        };
        return productRepository.findAll(new CatalogFilter(categoryId,search,min,max,inStock).specification(),
                PageRequest.of(Math.max(0,page), Math.clamp(size,1,100), ordering.and(Sort.by("id"))))
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse getActiveProduct(Long productId) {
        Product product = productRepository.findByIdAndActiveTrueAndSellerEnabledTrueAndSellerSellerApprovedTrue(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        if (!product.getCategory().isActive()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.");
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> sellerProducts(AuthenticatedUser principal, int page, int size) {
        return productRepository.findBySellerIdAndArchivedFalse(principal.id(), pageRequest(page, size)).map(this::toResponse);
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
        events.inventory(inventory, "Listing created");
        product.setInventory(inventory);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse update(AuthenticatedUser principal, Long productId, ProductRequest request) {
        approvedSeller(principal.id());
        Inventory inventory = inventoryRepository.lockByProductId(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        Product product = findSellerProduct(principal.id(), productId);
        apply(product, request, false);
        adjust(inventory,request.quantityOnHand(),"Seller adjustment");
        productRepository.save(product);
        inventoryRepository.save(inventory);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse updateInventory(AuthenticatedUser principal, Long productId, int quantityOnHand) {
        approvedSeller(principal.id());
        Inventory inventory = inventoryRepository.lockByProductId(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
        Product product = findSellerProduct(principal.id(), productId);
        adjust(inventory,quantityOnHand,"Seller adjustment");
        return toResponse(product);
    }

    @Transactional
    public void updateAdminInventory(Long productId,int quantityOnHand) {
        var inventory = inventoryRepository.lockByProductId(productId)
                .filter(i -> !i.getProduct().isArchived())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found."));
        adjust(inventory,quantityOnHand,"Admin adjustment");
    }

    private void adjust(Inventory inventory,int quantityOnHand,String reason) {
        if (quantityOnHand < inventory.getQuantityReserved()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Quantity cannot be lower than already reserved stock.");
        }
        if (quantityOnHand != inventory.getQuantityOnHand()) {
            inventory.setQuantityOnHand(quantityOnHand);
            events.inventory(inventory,reason);
        }
    }

    @Transactional
    public ProductResponse setActive(AuthenticatedUser principal, Long productId, boolean active) {
        approvedSeller(principal.id());
        Product product = findSellerProduct(principal.id(), productId);
        product.setActive(active);
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public int recategorize(AuthenticatedUser seller, Long sourceId, Long targetId, Long productId) {
        approvedSeller(seller.id());
        if (sourceId.equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Select a different category.");
        }
        var target = categoryRepository.lockById(targetId).filter(c -> c.isActive())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,"Choose an active destination category."));
        int moved = productRepository.recategorize(seller.id(),sourceId,productId,target);
        if (moved==0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"No matching listings. Refresh and select a listing again.");
        }
        return moved;
    }

    @Transactional
    public void archive(AuthenticatedUser principal, Long productId) {
        approvedSeller(principal.id());
        var product = findSellerProduct(principal.id(), productId);
        product.setActive(false);
        product.setArchived(true);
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
        if (request.listPrice() != null && request.listPrice().compareTo(request.price()) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Original price must be at least the selling price.");
        }
        product.setListPrice(request.listPrice());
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
        return productRepository.findByIdAndSellerIdAndArchivedFalse(productId, sellerId)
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
                product.getSeller().getId(), sellerName, available, product.getListPrice(), inventory == null ? 0 : inventory.getQuantityOnHand(),
                inventory == null ? 0 : inventory.getQuantityReserved());
    }
}
