package com.stockflow.auth.repository;

import com.stockflow.auth.entity.EmailVerificationToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {
    boolean existsByUserIdAndConsumedFalseAndExpiresAtAfter(Long userId, java.time.LocalDateTime expiresAt);

    void deleteByUserIdAndConsumedFalse(Long userId);

    void deleteByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM EmailVerificationToken t WHERE t.tokenHash = :tokenHash")
    Optional<EmailVerificationToken> lockByTokenHash(@Param("tokenHash") String tokenHash);
}
