package com.stockflow.auth;

import org.springframework.beans.factory.annotation.Value;
import com.stockflow.user.repository.RefreshTokenRepository;
import com.stockflow.user.repository.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class PasswordRecovery {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate db;
    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final String frontend;
    private final AccountMail mail;

    public PasswordRecovery(JdbcTemplate db, UserRepository users, RefreshTokenRepository tokens,
                            PasswordEncoder encoder, @Value("${stockflow.frontend-url:http://127.0.0.1:5173}") String frontend,
                            AccountMail mail) {
        this.db=db; this.users=users; this.tokens=tokens; this.encoder=encoder; this.frontend=frontend; this.mail=mail;
    }
    public record Forgot(@NotBlank @Email @Size(max=150) String email) {}
    public record Reset(@NotBlank @Size(max=128) String token, @NotBlank @Size(min=8,max=72) String password) {}

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public void forgot(@Valid @RequestBody Forgot request) {
        if (!mail.enabled() && !mail.localTokens()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Password recovery delivery is unavailable.");
        db.update("DELETE FROM password_resets WHERE expires_at<=NOW()");
        users.findByEmail(request.email().trim().toLowerCase(Locale.ROOT)).filter(u -> u.isEnabled()).ifPresent(user -> {
            users.lockAccount(user.getId()).orElseThrow();
            var recent = db.queryForList("""
                SELECT user_id FROM password_resets WHERE user_id=? AND expires_at>DATE_ADD(NOW(), INTERVAL 29 MINUTE)
                """, Long.class,user.getId());
            if (!recent.isEmpty()) return;
            byte[] random = new byte[32];
            RANDOM.nextBytes(random);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
            db.update("""
                INSERT INTO password_resets(user_id,token_hash,expires_at) VALUES(?,?,DATE_ADD(NOW(), INTERVAL 30 MINUTE))
                ON DUPLICATE KEY UPDATE token_hash=VALUES(token_hash),expires_at=VALUES(expires_at)
                """,user.getId(),hash(token));
            mail.queue(user.getId(),user.getEmail(),"RESET",token,java.time.LocalDateTime.now().plusMinutes(30));
            if (mail.localTokens()) db.update("""
                INSERT INTO local_recovery_mail(user_id,recovery_link,expires_at) VALUES(?,?,DATE_ADD(NOW(), INTERVAL 30 MINUTE))
                ON DUPLICATE KEY UPDATE recovery_link=VALUES(recovery_link),expires_at=VALUES(expires_at)
                """,user.getId(),frontend+"/reset-password#token="+token);
        });
    }
    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void reset(@Valid @RequestBody Reset request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password exceeds 72 bytes.");
        }
        var ids = db.queryForList("SELECT user_id FROM password_resets WHERE token_hash=? AND expires_at>NOW() FOR UPDATE",
                Long.class, hash(request.token()));
        var user = ids.stream().findFirst().flatMap(users::findById).filter(u -> u.isEnabled())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,"Reset link is invalid or expired."));
        db.update("DELETE FROM account_mail WHERE user_id=? AND purpose='RESET'",user.getId());
        user.setCredentialsVersion(user.getCredentialsVersion()+1);
        user.setPasswordHash(encoder.encode(request.password()));
        tokens.deleteByUserId(user.getId());
        db.update("DELETE FROM password_resets WHERE user_id=?",user.getId());
    }
    private static String hash(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
