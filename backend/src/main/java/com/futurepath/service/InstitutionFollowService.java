package com.futurepath.service;

import com.futurepath.dto.FollowRequestDTO;
import com.futurepath.dto.InstitutionFollowDTO;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionFollow;
import com.futurepath.repository.InstitutionFollowRepository;
import com.futurepath.repository.InstitutionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

/**
 * Follow / unfollow institutions and manage notification preferences.
 * Follows store explicit consent time and a random unsubscribe token. No email
 * addresses are copied into subscription records.
 */
@Service
public class InstitutionFollowService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final InstitutionFollowRepository followRepository;
    private final InstitutionRepository institutionRepository;
    private final Clock clock;

    public InstitutionFollowService(InstitutionFollowRepository followRepository,
                                    InstitutionRepository institutionRepository,
                                    Clock clock) {
        this.followRepository = followRepository;
        this.institutionRepository = institutionRepository;
        this.clock = clock;
    }

    @Transactional
    public InstitutionFollowDTO follow(Long userId, FollowRequestDTO request) {
        if (request == null || request.getInstitutionId() == null) {
            throw new IllegalArgumentException("An institution is required");
        }
        Institution institution = institutionRepository.findById(request.getInstitutionId())
                .orElseThrow(() -> new IllegalArgumentException("Institution was not found"));
        InstitutionFollow follow = followRepository
                .findByUserIdAndInstitutionId(userId, institution.getId()).orElse(null);
        Instant now = clock.instant();
        if (follow == null) {
            if (request.getConsent() != null && !request.getConsent()) {
                throw new IllegalArgumentException("Consent is required to receive notifications");
            }
            follow = new InstitutionFollow();
            follow.setUserId(userId);
            follow.setInstitutionId(institution.getId());
            follow.setConsentAt(now);
            follow.setCreatedAt(now);
            follow.setUnsubscribeToken(newUnsubscribeToken());
        } else if (follow.getUnsubscribedAt() != null) {
            if (request.getConsent() != null && !request.getConsent()) {
                throw new IllegalArgumentException("Consent is required to receive notifications");
            }
            follow.setUnsubscribedAt(null);
            follow.setConsentAt(now);
            follow.setUnsubscribeToken(newUnsubscribeToken());
        }
        if (request.getSchoolOpenNotifications() != null) {
            follow.setSchoolOpenNotifications(request.getSchoolOpenNotifications());
        }
        if (request.getClosingReminders() != null) {
            follow.setClosingReminders(request.getClosingReminders());
        }
        follow.setUpdatedAt(now);
        return toDto(followRepository.save(follow), institution);
    }

    @Transactional
    public void unfollow(Long userId, Long institutionId) {
        followRepository.findByUserIdAndInstitutionId(userId, institutionId)
                .ifPresent(followRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<InstitutionFollowDTO> listForUser(Long userId) {
        return followRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(follow -> toDto(follow, institutionRepository.findById(follow.getInstitutionId()).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isFollowing(Long userId, Long institutionId) {
        return followRepository.findByUserIdAndInstitutionId(userId, institutionId)
                .filter(follow -> follow.getUnsubscribedAt() == null)
                .isPresent();
    }

    @Transactional
    public InstitutionFollowDTO updatePreferences(Long userId, Long institutionId, FollowRequestDTO request) {
        InstitutionFollow follow = followRepository.findByUserIdAndInstitutionId(userId, institutionId)
                .orElseThrow(() -> new IllegalArgumentException("You do not follow this institution"));
        if (request != null) {
            if (request.getSchoolOpenNotifications() != null) {
                follow.setSchoolOpenNotifications(request.getSchoolOpenNotifications());
            }
            if (request.getClosingReminders() != null) {
                follow.setClosingReminders(request.getClosingReminders());
            }
        }
        follow.setUpdatedAt(clock.instant());
        return toDto(followRepository.save(follow),
                institutionRepository.findById(institutionId).orElse(null));
    }

    /**
     * Unsubscribes using a non-guessable token. The response exposes only the
     * institution name, never the user's email address.
     */
    @Transactional(readOnly = true)
    public InstitutionFollowDTO previewUnsubscribe(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("An unsubscribe token is required");
        }
        InstitutionFollow follow = followRepository.findByUnsubscribeToken(rawToken.trim())
                .orElseThrow(() -> new IllegalArgumentException("This unsubscribe link is not valid"));
        return toDto(follow, institutionRepository.findById(follow.getInstitutionId()).orElse(null));
    }

    @Transactional
    public InstitutionFollowDTO unsubscribe(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("An unsubscribe token is required");
        }
        InstitutionFollow follow = followRepository.findByUnsubscribeToken(rawToken.trim())
                .orElseThrow(() -> new IllegalArgumentException("This unsubscribe link is not valid"));
        Instant now = clock.instant();
        if (follow.getUnsubscribedAt() == null) {
            follow.setUnsubscribedAt(now);
            follow.setSchoolOpenNotifications(false);
            follow.setClosingReminders(false);
            follow.setUpdatedAt(now);
            followRepository.save(follow);
        }
        return toDto(follow, institutionRepository.findById(follow.getInstitutionId()).orElse(null));
    }

    private InstitutionFollowDTO toDto(InstitutionFollow follow, Institution institution) {
        InstitutionFollowDTO dto = new InstitutionFollowDTO();
        dto.setId(follow.getId());
        dto.setInstitutionId(follow.getInstitutionId());
        dto.setInstitutionName(institution != null ? institution.getName() : "Unknown institution");
        dto.setInstitutionType(institution != null && institution.getType() != null
                ? institution.getType().name() : null);
        dto.setProvince(institution != null ? institution.getProvince() : null);
        dto.setApplicationUrl(institution != null ? institution.getApplicationUrl() : null);
        dto.setSchoolOpenNotifications(follow.isSchoolOpenNotifications());
        dto.setClosingReminders(follow.isClosingReminders());
        dto.setConsentAt(follow.getConsentAt());
        dto.setUnsubscribedAt(follow.getUnsubscribedAt());
        dto.setCreatedAt(follow.getCreatedAt());
        return dto;
    }

    private static String newUnsubscribeToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
