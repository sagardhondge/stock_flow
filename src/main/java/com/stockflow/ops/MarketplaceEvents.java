package com.stockflow.ops;

import com.stockflow.catalog.entity.Inventory;
import com.stockflow.orders.entity.CustomerOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class MarketplaceEvents {
    private final JdbcTemplate db;
    public MarketplaceEvents(JdbcTemplate db) {
        this.db = db;
    }

    public void notifyUser(Long userId, String subject, String body) {
        db.update("INSERT INTO notifications(user_id,subject,body) VALUES (?,?,?)",userId,subject,body);
    }

    public void order(CustomerOrder order, String event) {
        String message = "Order " + order.getOrderNumber() + " · " + event;
        notifyUser(order.getCustomer().getId(),event,message);
        if (!order.getSeller().getId().equals(order.getCustomer().getId())) {
            notifyUser(order.getSeller().getId(),event,message);
        }
    }

    public void inventory(Inventory stock, String reason) {
        int available = stock.getQuantityOnHand() - stock.getQuantityReserved();
        var previous = db.queryForList("SELECT on_hand-reserved FROM inventory_history WHERE product_id=? ORDER BY id DESC LIMIT 1 FOR UPDATE",
                Integer.class, stock.getProduct().getId());
        db.update("INSERT INTO inventory_history(product_id,reason,on_hand,reserved) VALUES (?,?,?,?)",
                stock.getProduct().getId(), reason, stock.getQuantityOnHand(), stock.getQuantityReserved());
        if (available <= 5 && (previous.isEmpty() || previous.getFirst() > 5)) {
            var recipients = new java.util.LinkedHashSet<>(db.queryForList("""
                    SELECT u.id FROM users u JOIN user_roles ur ON ur.user_id=u.id
                    JOIN roles r ON r.id=ur.role_id WHERE r.name='ROLE_ADMIN' AND u.enabled
                    """,Long.class));
            recipients.add(stock.getProduct().getSeller().getId());
            for (Long id : recipients) notifyUser(id,"Low stock",stock.getProduct().getName() + ": " + available + " available.");
        }
    }
}
