package com.futurepath.service;

import com.futurepath.entity.AuthSession;
import com.futurepath.entity.User;
import com.futurepath.repository.AuthSessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionTokenServiceTest {

    @Mock
    private AuthSessionRepository sessionRepository;

    @InjectMocks
    private SessionTokenService sessionTokenService;

    @Test
    void issuesRandomExpiringTokenAndStoresOnlyItsHash() {
        User user = new User();
        user.setId(42L);
        when(sessionRepository.save(any(AuthSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SessionTokenService.IssuedSession issued = sessionTokenService.issue(user, 12L);

        ArgumentCaptor<AuthSession> savedSession = ArgumentCaptor.forClass(AuthSession.class);
        verify(sessionRepository, never()).deleteAllByExpiresAtBefore(any());
        verify(sessionRepository).save(savedSession.capture());
        AuthSession persisted = savedSession.getValue();
        assertNotNull(issued.accessToken());
        assertNotEquals(issued.accessToken(), persisted.getTokenHash());
        assertTrue(persisted.getTokenHash().length() >= 40);
        assertTrue(issued.expiresAt().isAfter(persisted.getCreatedAt()));
        assertTrue(issued.expiresAt().isBefore(persisted.getCreatedAt().plusHours(9)));
        assertNotNull(persisted.getUserId());
        assertNotNull(persisted.getStudentId());
    }

    @Test
    void purgesExpiredSessionsInScheduledJob() {
        sessionTokenService.purgeExpiredSessions();
        verify(sessionRepository).deleteAllByExpiresAtBefore(any());
    }
}
