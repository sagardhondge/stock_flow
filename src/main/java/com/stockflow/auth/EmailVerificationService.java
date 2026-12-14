package com.stockflow.auth;

import com.stockflow.auth.entity.EmailVerificationToken;
import com.stockflow.auth.repository.EmailVerificationTokenRepository;
import com.stockflow.user.entity.User;
import com.stockflow.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class EmailVerificationService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final com.stockflow.ops.MarketplaceEvents events;
    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final AccountMail mail;
    private final long tokenMinutes;

    public EmailVerificationService(EmailVerificationTokenRepository tokenRepository,
                                    UserRepository userRepository,
                                    @Value("${app.email-verification.token-minutes:30}") long tokenMinutes, com.stockflow.ops.MarketplaceEvents events, AccountMail mail) {
        this.mail = mail;
        this.events = events;
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.tokenMinutes = tokenMinutes;
    }

    @Transactional
    public String issueToken(User user) {
        userRepository.lockAccount(user.getId()).orElseThrow();
        if (tokenRepository.existsByUserIdAndConsumedFalseAndExpiresAtAfter(user.getId(),
                LocalDateTime.now().plusMinutes(tokenMinutes).minusSeconds(60))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Wait one minute before requesting another verification email.");
        }
        tokenRepository.deleteByUserIdAndConsumedFalse(user.getId());
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash(hash(rawToken));
        token.setExpiresAt(LocalDateTime.now().plusMinutes(tokenMinutes));
        tokenRepository.save(token);
        mail.queue(user.getId(),user.getEmail(),"VERIFY",rawToken,token.getExpiresAt());
        return rawToken;
    }

    @Transactional
    public void verify(String rawToken) {
        EmailVerificationToken token = tokenRepository.lockByTokenHash(hash(rawToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification token is invalid or expired."));
        if (token.isConsumed() || !token.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification token is invalid or expired.");
        }
        User user = token.getUser();
        user.setEmailVerified(true);
        events.notifyUser(user.getId(), "Email verified", "Your StockFlow email address is verified.");
        userRepository.save(user);
        token.setConsumed(true);
        tokenRepository.save(token);
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not hash verification token.", exception);
        }
    }
}
