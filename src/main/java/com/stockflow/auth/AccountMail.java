package com.stockflow.auth;

import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AccountMail {
    private final JdbcTemplate db;
    private final boolean enabled;
    private final boolean exposeToken;
    private final String frontend;

    public AccountMail(JdbcTemplate db, @Value("${stockflow.mail.enabled:true}") boolean enabled,
                       @Value("${app.email-verification.expose-token:false}") boolean exposeToken,
                       @Value("${stockflow.frontend-url:http://127.0.0.1:5173}") String frontend) {
        this.db = db;
        this.enabled = enabled;
        this.exposeToken = exposeToken;
        this.frontend = frontend.replaceAll("/+$", "");
    }

    public boolean enabled() { return enabled; }
    public boolean localTokens() { return !enabled && exposeToken; }

    public void queue(Long userId, String email, String purpose, String token, LocalDateTime expires) {
        if (!enabled) return;
        String path = purpose.equals("VERIFY") ? "/verify" : "/reset-password";
        db.update("DELETE FROM account_mail WHERE user_id=? AND purpose=?",userId,purpose);
        db.update("""
                INSERT INTO account_mail(user_id,recipient,purpose,link,expires_at)
                VALUES(?,?,?,?,?)
                """,userId,email,purpose,frontend+path+"#token="+token,expires);
    }
}
