package com.futurepath.service;

import com.futurepath.entity.ApplicationNotification;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;
import com.futurepath.entity.InstitutionFollow;
import com.futurepath.entity.User;
import com.futurepath.repository.ApplicationNotificationRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionFollowRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationNotificationServiceTest {

    private static final ZoneId SA = ZoneId.of("Africa/Johannesburg");

    @Mock private ApplicationNotificationRepository notificationRepository;
    @Mock private InstitutionFollowRepository followRepository;
    @Mock private InstitutionApplicationCycleRepository cycleRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private UserRepository userRepository;

    private RecordingEmailService emailService;
    private ApplicationNotificationService service;
    private Institution institution;
    private InstitutionFollow follow;
    private final List<ApplicationNotification> stored = new ArrayList<>();
    private final Map<String, ApplicationNotification> byKey = new HashMap<>();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-17T06:00:00Z"), SA); // 17 Oct 2026, 08:00 SAST
        emailService = new RecordingEmailService();
        service = new ApplicationNotificationService(notificationRepository, followRepository,
                cycleRepository, institutionRepository, userRepository, emailService, clock);
        ReflectionTestUtils.setField(service, "notificationsEnabled", true);

        institution = new Institution();
        institution.setId(1L);
        institution.setName("University of Johannesburg");
        institution.setApplicationUrl("https://www.uj.ac.za/apply");

        follow = new InstitutionFollow();
        follow.setId(2L);
        follow.setUserId(3L);
        follow.setInstitutionId(1L);
        follow.setUnsubscribeToken("token-abc");
        follow.setConsentAt(Instant.now());

        org.mockito.Mockito.lenient().when(notificationRepository.existsByEventKey(anyString()))
                .thenAnswer(inv -> byKey.containsKey(inv.getArgument(0)));
        org.mockito.Mockito.lenient().when(notificationRepository.save(any(ApplicationNotification.class))).thenAnswer(inv -> {
            ApplicationNotification n = inv.getArgument(0);
            if (n.getId() == null) {
                n.setId((long) stored.size() + 1);
                stored.add(n);
                byKey.put(n.getEventKey(), n);
            }
            return n;
        });
    }

    private InstitutionApplicationCycle cycle(LocalDate opening, LocalDate closing, LocalTime time,
                                              DateClassification classification, VerificationStatus verification) {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setId(50L);
        cycle.setInstitution(institution);
        cycle.setAcademicYear(2027);
        cycle.setIntake("MAIN");
        cycle.setOpeningDate(opening);
        cycle.setClosingDate(closing);
        cycle.setClosingTime(time);
        cycle.setDateClassification(classification);
        cycle.setVerificationStatus(verification);
        return cycle;
    }

    @Test
    void queuesClosingRemindersForVerifiedCycleOnlyOnce() {
        InstitutionApplicationCycle verified = cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31),
                null, DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        when(cycleRepository.findByDateClassificationAndVerificationStatus(
                DateClassification.VERIFIED, VerificationStatus.VERIFIED)).thenReturn(List.of(verified));
        when(followRepository.findByInstitutionIdAndUnsubscribedAtIsNull(1L)).thenReturn(List.of(follow));

        int first = service.generateDueNotifications();
        int second = service.generateDueNotifications();

        assertEquals(1, first);
        assertEquals(0, second);
        assertEquals(1, stored.size());
        assertEquals("CLOSING_14", stored.get(0).getEventType());
        assertEquals(InstitutionApplicationNotificationStatus.PENDING, stored.get(0).getStatus());
    }

    @Test
    void expectedCyclesNeverProduceNotifications() {
        // Repository query only returns verified cycles, so an expected cycle has no events.
        when(cycleRepository.findByDateClassificationAndVerificationStatus(
                DateClassification.VERIFIED, VerificationStatus.VERIFIED)).thenReturn(List.of());

        assertEquals(0, service.generateDueNotifications());
        assertEquals(0, stored.size());
    }

    @Test
    void deadlineChangeCancelsPendingAndQueuesOneChangeNotice() {
        InstitutionApplicationCycle old = cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31),
                null, DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        ApplicationNotification pending = new ApplicationNotification();
        pending.setId(9L);
        pending.setCycleId(50L);
        pending.setEventType("CLOSING_14");
        pending.setStatus("PENDING");
        when(notificationRepository.findByCycleIdAndStatus(50L, "PENDING")).thenReturn(List.of(pending));
        when(followRepository.findByInstitutionIdAndUnsubscribedAtIsNull(1L)).thenReturn(List.of(follow));

        InstitutionApplicationCycle changed = cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 11, 30),
                null, DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        service.handleDeadlineChanged(changed, old.getClosingDate(), old.getClosingTime());

        assertEquals("CANCELLED", pending.getStatus());
        assertEquals(1, stored.size());
        assertEquals("DEADLINE_CHANGED", stored.get(0).getEventType());
    }

    @Test
    void deliveryMarksNotificationSentWhenEmailSucceeds() {
        ApplicationNotification notification = new ApplicationNotification();
        notification.setId(1L);
        notification.setUserId(3L);
        notification.setInstitutionId(1L);
        notification.setCycleId(50L);
        notification.setEventType("CLOSING_14");
        notification.setEventKey("CLOSING_14:50:2026-10-31:3");
        notification.setStatus("PENDING");

        InstitutionApplicationCycle verified = cycle(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31),
                null, DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        User user = new User();
        user.setId(3L);
        user.setName("Test Student");
        user.setEmail("student@example.com");

        when(notificationRepository.findByStatusOrderByCreatedAtAsc("PENDING")).thenReturn(List.of(notification));
        when(notificationRepository.findByStatusOrderByCreatedAtAsc("FAILED")).thenReturn(List.of());
        when(cycleRepository.findById(50L)).thenReturn(Optional.of(verified));
        when(followRepository.findByUserIdAndInstitutionId(3L, 1L)).thenReturn(Optional.of(follow));
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        when(institutionRepository.findById(1L)).thenReturn(Optional.of(institution));
        int sent = service.deliverPending();

        assertEquals(1, sent);
        assertEquals("SENT", notification.getStatus());
        assertNotNull(notification.getSentAt());
    }

    private static final class InstitutionApplicationNotificationStatus {
        static final String PENDING = "PENDING";
    }

    private static final class RecordingEmailService extends EmailService {
        RecordingEmailService() {
            super(null, "", "no-reply@futurepath.test", "FuturePath", "https://futurepath.test", null);
        }

        @Override
        public String unsubscribeUrl(String rawToken) {
            return "https://futurepath.test/unsubscribe?token=" + rawToken;
        }

        @Override
        public boolean sendApplicationNotificationEmail(String recipient, String subject,
                                                        String templateName, Map<String, String> values) {
            return true;
        }
    }
}
