package com.stockflow.auth;

import jakarta.mail.MessagingException;
import java.nio.charset.StandardCharsets;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

@Service
public class AccountMailDelivery {
    private final JdbcTemplate db;
    private final JavaMailSender sender;
    private final boolean enabled;
    private final String from;

    public AccountMailDelivery(JdbcTemplate db, JavaMailSender sender,
                               @Value("${stockflow.mail.enabled:true}") boolean enabled,
                               @Value("${STOCKFLOW_MAIL_FROM:}") String from) {
        this.db = db;
        this.sender = sender;
        this.enabled = enabled;
        this.from = from;
    }

    @Scheduled(fixedDelayString="${stockflow.mail.poll-ms:5000}", initialDelayString="${stockflow.mail.poll-ms:5000}")
    @Transactional
    public void deliver() {
        if (!enabled) return;
        db.update("""
                DELETE m FROM account_mail m JOIN users u ON u.id=m.user_id
                WHERE m.expires_at<=NOW(6) OR NOT u.enabled OR m.recipient<>u.email
                   OR (m.purpose='VERIFY' AND u.email_verified)
                """);
        var messages = db.queryForList("""
                SELECT * FROM account_mail WHERE attempts<5 AND available_at<=NOW(6)
                ORDER BY id LIMIT 2 FOR UPDATE SKIP LOCKED
                """);
        for (var row : messages) {
            long id = ((Number) row.get("id")).longValue();
            String action = row.get("purpose").equals("VERIFY") ? "Verify your email" : "Reset your password";
            String link = (String) row.get("link");
            try {
                var message = sender.createMimeMessage();
                var helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
                helper.setFrom(from);
                helper.setTo((String) row.get("recipient"));
                helper.setSubject("StockFlow · " + action);
                String plain = action + "\n\n" + link + "\n\nThis link expires soon and works once. If you did not request it, you can ignore this email.";
                String html = "<h1>StockFlow</h1><h2>" + action + "</h2><p><a href=\"" +
                        HtmlUtils.htmlEscape(link) + "\">" + action + "</a></p>" +
                        "<p>This link expires soon and works once. If you did not request it, you can ignore this email.</p>";
                helper.setText(plain,html);
                sender.send(message);
                db.update("DELETE FROM account_mail WHERE id=?",id);
            } catch (MailException | MessagingException | IllegalArgumentException ex) {
                db.update("""
                        UPDATE account_mail SET attempts=attempts+1,
                        available_at=DATE_ADD(NOW(),INTERVAL 1 MINUTE) WHERE id=?
                        """,id);
                // SMTP exception text can contain addresses or credentials.
                LoggerFactory.getLogger(getClass()).warn("Account email {} deferred. Failure type {}",id,ex.getClass().getSimpleName());
            }
        }
    }
}
