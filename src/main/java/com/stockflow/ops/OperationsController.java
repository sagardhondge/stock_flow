package com.stockflow.ops;

import com.stockflow.catalog.ProductService;
import com.stockflow.catalog.dto.InventoryUpdateRequest;
import com.stockflow.orders.OrderService;
import com.stockflow.orders.dto.OrderResponse;
import com.stockflow.orders.dto.OrderStatusRequest;
import com.stockflow.security.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class OperationsController {
    private final JdbcTemplate db;
    private final OrderService orders;

    private final ProductService products;

    public OperationsController(JdbcTemplate db, OrderService orders, ProductService products) {
        this.db = db;
        this.orders = orders;
        this.products = products;
    }

    @GetMapping("/seller/reports")
    @PreAuthorize("hasRole('SELLER')")
    public Map<String,Object> sellerReport(@AuthenticationPrincipal AuthenticatedUser user) {
        return report(user.id());
    }

    @GetMapping("/admin/reports")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String,Object> adminReport() {
        var result = report(null);
        result.put("customers", roleCount("ROLE_CUSTOMER"));
        result.put("sellers", roleCount("ROLE_SELLER"));
        return result;
    }

    private Long roleCount(String role) {
        return db.queryForObject("SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE r.name=?", Long.class, role);
    }

    private Map<String,Object> report(Long sellerId) {
        var result = new LinkedHashMap<>(db.queryForMap("""
            SELECT COUNT(*) AS orders, COUNT(CASE WHEN status='PENDING' THEN 1 END) AS pending,
            COALESCE(SUM(CASE WHEN payment_status='PAID' THEN total_amount ELSE 0 END),0) AS revenue
            FROM customer_orders WHERE (? IS NULL OR seller_id=?)
            """, sellerId, sellerId));
        result.putAll(db.queryForMap("""
            SELECT COUNT(*) AS products, COUNT(CASE WHEN i.quantity_on_hand-i.quantity_reserved<=5 THEN 1 END) AS lowStock
            FROM products p JOIN inventory i ON p.id=i.product_id WHERE NOT p.archived AND (? IS NULL OR p.seller_id=?)
            """, sellerId, sellerId));
        result.put("sales", db.queryForList("""
            SELECT DATE(created_at) AS day, COUNT(*) AS orders, SUM(total_amount) AS revenue FROM customer_orders
            WHERE payment_status='PAID' AND created_at >= CURRENT_DATE - INTERVAL 29 DAY AND (? IS NULL OR seller_id=?)
            GROUP BY DATE(created_at) ORDER BY day DESC
            """, sellerId, sellerId));
        return result;
    }

    @GetMapping("/seller/reports/{section}")
    @PreAuthorize("hasRole('SELLER')")
    public List<Map<String,Object>> sellerRows(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String section,
                                                @RequestParam(defaultValue="0") int page) {
        return stockRows(section, user.id(), page);
    }

    private List<Map<String,Object>> stockRows(String section, Long sellerId, int page) {
        String sql = switch (section) {
            case "inventory" -> """
                SELECT h.id,p.name,h.reason,h.on_hand AS onHand,h.reserved,h.recorded_at AS recorded
                FROM inventory_history h JOIN products p ON h.product_id=p.id
                WHERE (? IS NULL OR p.seller_id=?) ORDER BY h.id DESC
                """;
            case "low-stock" -> """
                SELECT p.id,p.name,p.sku,i.quantity_on_hand-i.quantity_reserved AS available
                FROM products p JOIN inventory i ON i.product_id=p.id
                WHERE NOT p.archived AND i.quantity_on_hand-i.quantity_reserved<=5 AND (? IS NULL OR p.seller_id=?) ORDER BY available,p.id
                """;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
        return db.queryForList(sql + " LIMIT 20 OFFSET ?", sellerId, sellerId, offset(page));
    }

    private long offset(int page) { return 20L * Math.max(0,page); }

    @GetMapping("/admin/reports/{section}")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String,Object>> adminRows(@PathVariable String section, @RequestParam(defaultValue="0") int page) {
        if (section.equals("inventory") || section.equals("low-stock")) return stockRows(section,null,page);
        String sql = switch (section) {
            case "users" -> """
                SELECT u.id,u.email,u.first_name AS firstName,u.last_name AS lastName,u.enabled,u.seller_approved AS approved,
                  (SELECT GROUP_CONCAT(r.name ORDER BY r.name SEPARATOR ', ') FROM user_roles ur JOIN roles r ON r.id=ur.role_id
                   WHERE ur.user_id=u.id) AS roles FROM users u
                """;
            case "listings" -> "SELECT p.id,p.name,p.sku,p.price,p.active,i.quantity_on_hand AS onHand FROM products p JOIN inventory i ON p.id=i.product_id WHERE NOT p.archived";
            case "orders", "payments" -> """
                SELECT id,order_number AS orderNumber,status,total_amount AS amount,payment_status AS payment,
                payment_method AS method,payment_reference AS reference FROM customer_orders
                """;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
        return db.queryForList(sql + " ORDER BY id DESC LIMIT 20 OFFSET ?",offset(page));
    }

    @PatchMapping("/admin/products/{id}/inventory")
    @PreAuthorize("hasRole('ADMIN')")
    public void inventory(@PathVariable Long id,@Valid @RequestBody InventoryUpdateRequest request) {
        products.updateAdminInventory(id,request.quantityOnHand());
    }

    public record ListingStatus(boolean active) {}

    @PatchMapping("/admin/products/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public void listing(@PathVariable Long id, @RequestBody ListingStatus request) {
        if (db.update("UPDATE products SET active=? WHERE id=? AND NOT archived",request.active(),id)==0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Product not found.");
        }
    }

    @PatchMapping("/admin/orders/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public OrderResponse order(@PathVariable Long id,@Valid @RequestBody OrderStatusRequest request) {
        return orders.updateAdminStatus(id, request.status());
    }
}
