package com.futurepath.repository;

import com.futurepath.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /**
     * A user may have more than one stored token row (for example after concurrent requests or
     * rows left by an older release). Use the newest row instead of a single-result query, which
     * would throw IncorrectResultSizeDataAccessException and cause an HTTP 500.
     */
    Optional<PasswordResetToken> findFirstByUserIdOrderByCreatedAtDesc(Long userId);

    List<PasswordResetToken> findAllByUserId(Long userId);

    @Transactional
    void deleteAllByUserId(Long userId);

    @Transactional
    long deleteAllByExpiresAtBefore(LocalDateTime now);
}
