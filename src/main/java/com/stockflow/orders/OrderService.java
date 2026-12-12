package com.stockflow.orders;

import com.stockflow.cart.entity.CartItem;
import com.stockflow.cart.repository.CartItemRepository;
import com.stockflow.catalog.entity.Inventory;
import com.stockflow.catalog.repository.InventoryRepository;
import com.stockflow.catalog.repository.ProductRepository;
import com.stockflow.catalog.entity.Product;
import com.stockflow.orders.dto.OrderItemResponse;
import com.stockflow.orders.dto.OrderResponse;
import com.stockflow.orders.dto.ShippingAddressResponse;
import com.stockflow.orders.entity.CustomerOrder;
import com.stockflow.orders.entity.OrderItem;
import com.stockflow.orders.entity.OrderStatus;
import com.stockflow.payments.dto.DummyPaymentOutcome;
import com.stockflow.payments.entity.PaymentStatus;
import com.stockflow.payments.entity.PaymentMethod;
import com.stockflow.orders.repository.CustomerOrderRepository;
import com.stockflow.security.AuthenticatedUser;
import com.stockflow.user.entity.Address;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.AddressRepository;
import com.stockflow.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {
    private final CartItemRepository cartItemRepository;
    private final CustomerOrderRepository orderRepository;
    private final InventoryRepository inventoryRepository;
    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public OrderService(CartItemRepository cartItemRepository, CustomerOrderRepository orderRepository,
                        InventoryRepository inventoryRepository, AddressRepository addressRepository,
                        UserRepository userRepository, ProductRepository productRepository) {
        this.cartItemRepository = cartItemRepository;
        this.orderRepository = orderRepository;
        this.inventoryRepository = inventoryRepository;
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public List<OrderResponse> checkout(AuthenticatedUser principal, Long addressId) {
        User customer = userRepository.findById(principal.id()).filter(User::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        Address address = addressRepository.findByIdAndUserId(addressId, principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shipping address not found."));
        List<CartItem> cartItems = cartItemRepository.lockByUserIdOrderByCreatedAtAsc(principal.id());
        if (cartItems.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart is empty.");
        }

        Map<Long, Inventory> lockedInventory = new LinkedHashMap<>();
        List<CartItem> sortedItems = cartItems.stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId())).toList();
        for (CartItem cartItem : sortedItems) {
            var product = cartItem.getProduct();
            if (!product.isActive() || !product.getCategory().isActive()
                    || !product.getSeller().isEnabled() || !product.getSeller().isSellerApproved()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A cart product is no longer available.");
            }
            Inventory inventory = inventoryRepository.lockByProductId(product.getId())
                    .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
            if (inventory.getQuantityOnHand() - inventory.getQuantityReserved() < cartItem.getQuantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Stock changed for product " + product.getSku() + ".");
            }
            lockedInventory.put(product.getId(), inventory);
        }

        Map<Long, List<CartItem>> itemsBySeller = new LinkedHashMap<>();
        cartItems.forEach(item -> itemsBySeller.computeIfAbsent(item.getProduct().getSeller().getId(), ignored -> new ArrayList<>()).add(item));
        List<CustomerOrder> createdOrders = new ArrayList<>();
        for (List<CartItem> sellerItems : itemsBySeller.values()) {
            createdOrders.add(orderRepository.save(createOrder(customer, address, sellerItems, lockedInventory)));
        }
        cartItemRepository.deleteAllByUserId(principal.id());
        return createdOrders.stream().map(this::toResponse).toList();
    }

    @Transactional
    public OrderResponse buyNow(AuthenticatedUser principal, Long productId, int quantity, Long addressId) {
        User customer = userRepository.findById(principal.id()).filter(User::isEnabled)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found."));
        Address address = addressRepository.findByIdAndUserId(addressId, principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Shipping address not found."));
        Product product = productRepository.findByIdAndActiveTrueAndSellerEnabledTrueAndSellerSellerApprovedTrue(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product is unavailable."));
        if (!product.getCategory().isActive()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product is unavailable.");
        }
        Inventory inventory = inventoryRepository.lockByProductId(productId)
                .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
        if (inventory.getQuantityOnHand() - inventory.getQuantityReserved() < quantity) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough stock is available for this quantity.");
        }
        CartItem item = new CartItem();
        item.setProduct(product);
        item.setQuantity(quantity);
        CustomerOrder order = createOrder(customer, address, List.of(item), Map.of(productId, inventory));
        return toResponse(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> customerOrders(AuthenticatedUser principal, int page, int size) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(principal.id(), pageRequest(page, size)).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> sellerOrders(AuthenticatedUser principal, int page, int size) {
        return orderRepository.findBySellerIdOrderByCreatedAtDesc(principal.id(), pageRequest(page, size)).map(this::toResponse);
    }

    @Transactional
    public OrderResponse updateSellerStatus(AuthenticatedUser principal, Long orderId, OrderStatus nextStatus) {
        requireApprovedSeller(principal.id());
        CustomerOrder order = orderRepository.lockByIdAndSellerId(orderId, principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (nextStatus == OrderStatus.CONFIRMED && order.getPaymentStatus() != PaymentStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order must be paid before seller confirmation.");
        }
        transition(order, nextStatus);
        return toResponse(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse processDummyPayment(AuthenticatedUser principal, Long orderId,
                                             DummyPaymentOutcome outcome, PaymentMethod method) {
        CustomerOrder order = orderRepository.lockByIdAndCustomerId(orderId, principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (order.getStatus() != OrderStatus.PENDING || order.getPaymentStatus() != PaymentStatus.UNPAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order cannot be paid in its current state.");
        }

        order.setPaymentReference("DUMMY-" + UUID.randomUUID());
        order.setPaymentMethod(method);
        if (outcome == DummyPaymentOutcome.SUCCESS) {
            order.setPaymentStatus(PaymentStatus.PAID);
        } else {
            order.setPaymentStatus(PaymentStatus.FAILED);
            releaseReservedStock(order);
            order.setStatus(OrderStatus.CANCELLED);
        }
        return toResponse(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse cancelCustomerOrder(AuthenticatedUser principal, Long orderId) {
        CustomerOrder order = orderRepository.lockByIdAndCustomerId(orderId, principal.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        if (order.getStatus() != OrderStatus.PENDING && order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending or confirmed orders can be cancelled.");
        }
        releaseReservedStock(order);
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            order.setPaymentStatus(PaymentStatus.REFUNDED);
            order.setPaymentReference("DUMMY-REFUND-" + UUID.randomUUID());
        }
        order.setStatus(OrderStatus.CANCELLED);
        return toResponse(orderRepository.save(order));
    }

    private CustomerOrder createOrder(User customer, Address address, List<CartItem> cartItems,
                                      Map<Long, Inventory> lockedInventory) {
        CustomerOrder order = new CustomerOrder();
        order.setOrderNumber(UUID.randomUUID().toString());
        order.setCustomer(customer);
        order.setSeller(cartItems.getFirst().getProduct().getSeller());
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setShippingFullName(address.getFullName());
        order.setShippingPhone(address.getPhone());
        order.setShippingLine1(address.getLine1());
        order.setShippingLine2(address.getLine2());
        order.setShippingCity(address.getCity());
        order.setShippingState(address.getState());
        order.setShippingPostalCode(address.getPostalCode());
        order.setShippingCountry(address.getCountry());

        BigDecimal total = BigDecimal.ZERO;
        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItem cartItem : cartItems) {
            var product = cartItem.getProduct();
            Inventory inventory = lockedInventory.get(product.getId());
            inventory.setQuantityReserved(inventory.getQuantityReserved() + cartItem.getQuantity());
            inventoryRepository.save(inventory);

            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            total = total.add(lineTotal);
            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setSku(product.getSku());
            item.setProductName(product.getName());
            item.setUnitPrice(product.getPrice());
            item.setQuantity(cartItem.getQuantity());
            item.setLineTotal(lineTotal);
            orderItems.add(item);
        }
        order.setTotalAmount(total);
        order.setItems(orderItems);
        return order;
    }

    private void transition(CustomerOrder order, OrderStatus nextStatus) {
        if (order.getStatus() == OrderStatus.PENDING && nextStatus == OrderStatus.CONFIRMED) {
            order.setStatus(nextStatus);
            return;
        }
        if (order.getStatus() == OrderStatus.CONFIRMED && nextStatus == OrderStatus.PROCESSING) {
            order.setStatus(nextStatus);
            return;
        }
        if (order.getStatus() == OrderStatus.PROCESSING && nextStatus == OrderStatus.SHIPPED) {
            consumeReservedStock(order);
            order.setStatus(nextStatus);
            return;
        }
        if (order.getStatus() == OrderStatus.SHIPPED && nextStatus == OrderStatus.DELIVERED) {
            order.setStatus(nextStatus);
            return;
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Invalid order status transition.");
    }

    private void consumeReservedStock(CustomerOrder order) {
        for (OrderItem item : order.getItems().stream()
                .sorted(Comparator.comparing(orderItem -> orderItem.getProduct().getId())).toList()) {
            Inventory inventory = inventoryRepository.lockByProductId(item.getProduct().getId())
                    .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
            inventory.setQuantityReserved(inventory.getQuantityReserved() - item.getQuantity());
            inventory.setQuantityOnHand(inventory.getQuantityOnHand() - item.getQuantity());
            inventoryRepository.save(inventory);
        }
    }

    private void releaseReservedStock(CustomerOrder order) {
        for (OrderItem item : order.getItems().stream()
                .sorted(Comparator.comparing(orderItem -> orderItem.getProduct().getId())).toList()) {
            Inventory inventory = inventoryRepository.lockByProductId(item.getProduct().getId())
                    .orElseThrow(() -> new IllegalStateException("Product inventory is missing."));
            inventory.setQuantityReserved(inventory.getQuantityReserved() - item.getQuantity());
            inventoryRepository.save(inventory);
        }
    }

    private void requireApprovedSeller(Long sellerId) {
        User seller = userRepository.findById(sellerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Seller account not found."));
        if (!seller.isEnabled() || !seller.isSellerApproved()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Seller account is not approved.");
        }
    }

    private PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    private OrderResponse toResponse(CustomerOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(item -> new OrderItemResponse(item.getProduct().getId(), item.getSku(), item.getProductName(),
                        item.getUnitPrice(), item.getQuantity(), item.getLineTotal())).toList();
        ShippingAddressResponse shipping = new ShippingAddressResponse(order.getShippingFullName(), order.getShippingPhone(),
                order.getShippingLine1(), order.getShippingLine2(), order.getShippingCity(), order.getShippingState(),
                order.getShippingPostalCode(), order.getShippingCountry());
        return new OrderResponse(order.getId(), order.getOrderNumber(), order.getCustomer().getId(), order.getSeller().getId(),
                order.getStatus(), order.getPaymentStatus(), order.getPaymentMethod(), order.getPaymentReference(), order.getTotalAmount(),
                shipping, items, order.getCreatedAt());
    }
}
