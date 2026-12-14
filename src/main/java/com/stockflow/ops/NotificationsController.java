package com.stockflow.ops;

import com.stockflow.security.AuthenticatedUser;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me/notifications")
public class NotificationsController {
    private final JdbcTemplate db;
    public NotificationsController(JdbcTemplate db) { this.db = db; }

    @GetMapping
    public List<Map<String,Object>> list(@AuthenticationPrincipal AuthenticatedUser user, @RequestParam(defaultValue="0") int page) {
        return db.queryForList("""
            SELECT id,subject,body,read_at AS readAt,created_at AS createdAt FROM notifications
            WHERE user_id=? ORDER BY id DESC LIMIT 20 OFFSET ?
            """,user.id(),20L*Math.max(0,page));
    }

    @PatchMapping("/{id}/read")
    public void read(@AuthenticationPrincipal AuthenticatedUser user,@PathVariable Long id) {
        db.update("UPDATE notifications SET read_at=COALESCE(read_at,NOW()) WHERE id=? AND user_id=?",id,user.id());
    }
}
