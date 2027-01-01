package com.futurepath.service;

import com.futurepath.dto.ApplicationNotificationDTO;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Builds and delivers institution application notifications.
 * Only officially VERIFIED cycles generate events. EXPECTED, HISTORICAL,
 * UNVERIFIED and unannounced cycles never generate notifications.
 */
@Service
@Slf4j
public class ApplicationNotificationService {

    private static final ZoneId SOUTH_AFRICA = ZoneId.of("Africa/Johannesburg");
    private static final int MAX_ATTEMPTS = 5;
    private static final long OPENED_GRACE_HOURS = 48;

    private final ApplicationNotificationRepository notificationRepository;
    private final InstitutionFollowRepository followRepository;
    private final InstitutionApplicationCycleRepository cycleRepository;
    private final InstitutionRepository institutionRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final Clock clock;

    @Value("${app.notifications.enabled:true}")
    private boolean notificationsEnabled;

    public ApplicationNotificationService(
            ApplicationNotificationRepository notificationRepository,
            InstitutionFollowRepository followRepository,
            InstitutionApplicationCycleRepository cycleRepository,
            InstitutionRepository institutionRepository,
            UserRepository userRepository,
            EmailService emailService,
            Clock clock) {
        this.notificationRepository = notificationRepository;
        this.followRepository = followRepository;
        this.cycleRepository = cycleRepository;
        this.institutionRepository = institutionRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.notifications.cron:0 15 6 * * *}", zone = "Africa/Johannesburg")
    public void scheduledRun() {
        if (!notificationsEnabled) {
            return;
        }
        runNow();
    }

    @Transactional
    public void runNow() {
        generateDueNotifications();
        deliverPending();
    }

    @Transactional
    public int generateDueNotifications() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        List<InstitutionApplicationCycle> verifiedCycles = cycleRepository
                .findByDateClassificationAndVerificationStatus(
                        DateClassification.VERIFIED, VerificationStatus.VERIFIED);
        int queued = 0;
        for (InstitutionApplicationCycle cycle : verifiedCycles) {
            if (cycle.getInstitution() == null || cycle.getClosingDate() == null) {
                continue;
            }
            ZonedDateTime deadline = ApplicationStatusService.deadline(
                    cycle.getClosingDate(), cycle.getClosingTime(), SOUTH_AFRICA);
            if (deadline == null || !now.isBefore(deadline)) {
                continue;
            }
            String deadlineKey = deadlineKey(cycle);
            List<InstitutionFollow> follows = followRepository
                    .findByInstitutionIdAndUnsubscribedAtIsNull(cycle.getInstitution().getId());
            if (follows.isEmpty()) {
                continue;
            }
            ZonedDateTime openingStart = cycle.getOpeningDate() == null
                    ? null : cycle.getOpeningDate().atStartOfDay(SOUTH_AFRICA);
            boolean openedNow = openingStart != null
                    && !now.isBefore(openingStart)
                    && now.isBefore(openingStart.plusHours(OPENED_GRACE_HOURS));
            long daysLeft = ChronoUnit.DAYS.between(now.toLocalDate(), cycle.getClosingDate());

            for (InstitutionFollow follow : follows) {
                if (follow.isSchoolOpenNotifications() && openedNow) {
                    if (queue(follow, cycle, ApplicationNotification.EventType.OPENED, deadlineKey, now)) {
                        queued++;
                    }
                }
                if (follow.isClosingReminders()) {
                    ApplicationNotification.EventType event = null;
                    if (daysLeft <= 14 && daysLeft > 7) {
                        event = ApplicationNotification.EventType.CLOSING_14;
                    } else if (daysLeft <= 7 && daysLeft > 1) {
                        event = ApplicationNotification.EventType.CLOSING_7;
                    } else if (daysLeft <= 1 && daysLeft >= 0) {
                        event = ApplicationNotification.EventType.CLOSING_1;
                    }
                    if (event != null && queue(follow, cycle, event, deadlineKey, now)) {
                        queued++;
                    }
                }
            }
        }
        return queued;
    }

    /**
     * Called when a verified deadline changes. Pending reminders for the old
     * deadline are cancelled and one change notice is queued per follower.
     */
    @Transactional
    public void handleDeadlineChanged(InstitutionApplicationCycle cycle,
                                      LocalDate oldClosing, LocalTime oldTime) {
        if (cycle == null || cycle.getId() == null) {
            return;
        }
        cancelPendingForCycle(cycle.getId());
        if (cycle.getDateClassification() != DateClassification.VERIFIED
                || cycle.getVerificationStatus() != VerificationStatus.VERIFIED) {
            return;
        }
        ZonedDateTime now = ZonedDateTime.now(clock);
        ZonedDateTime newDeadline = ApplicationStatusService.deadline(
                cycle.getClosingDate(), cycle.getClosingTime(), SOUTH_AFRICA);
        if (newDeadline == null || !now.isBefore(newDeadline)) {
            return;
        }
        String newKey = deadlineKey(cycle);
        String oldKey = oldClosing == null ? null
                : oldClosing + (oldTime != null ? "T" + oldTime : "");
        if (newKey.equals(oldKey)) {
            return;
        }
        if (cycle.getInstitution() == null) {
            return;
        }
        for (InstitutionFollow follow : followRepository
                .findByInstitutionIdAndUnsubscribedAtIsNull(cycle.getInstitution().getId())) {
            queue(follow, cycle, ApplicationNotification.EventType.DEADLINE_CHANGED, newKey, now);
        }
    }

    @Transactional
    public void cancelPendingForCycle(Long cycleId) {
        for (ApplicationNotification notification :
                notificationRepository.findByCycleIdAndStatus(cycleId, ApplicationNotification.Status.PENDING.name())) {
            notification.setStatus(ApplicationNotification.Status.CANCELLED.name());
            notification.setUpdatedAt(clock.instant());
            notificationRepository.save(notification);
        }
    }

    private boolean queue(InstitutionFollow follow, InstitutionApplicationCycle cycle,
                          ApplicationNotification.EventType eventType, String deadlineKey, ZonedDateTime now) {
        String key = eventType.name() + ":" + cycle.getId() + ":" + deadlineKey + ":" + follow.getUserId();
        if (notificationRepository.existsByEventKey(key)) {
            return false;
        }
        ApplicationNotification notification = new ApplicationNotification();
        notification.setUserId(follow.getUserId());
        notification.setInstitutionId(cycle.getInstitution().getId());
        notification.setCycleId(cycle.getId());
        notification.setEventType(eventType.name());
        notification.setEventKey(key);
        notification.setStatus(ApplicationNotification.Status.PENDING.name());
        notification.setAttempts(0);
        notification.setScheduledFor(now.toInstant());
        notification.setCreatedAt(clock.instant());
        notification.setUpdatedAt(clock.instant());
        notificationRepository.save(notification);
        return true;
    }

    @Transactional
    public int deliverPending() {
        List<ApplicationNotification> candidates = new ArrayList<>();
        candidates.addAll(notificationRepository
                .findByStatusOrderByCreatedAtAsc(ApplicationNotification.Status.PENDING.name()));
        for (ApplicationNotification failed : notificationRepository
                .findByStatusOrderByCreatedAtAsc(ApplicationNotification.Status.FAILED.name())) {
            if (failed.getAttempts() < MAX_ATTEMPTS) {
                candidates.add(failed);
            }
        }
        int sent = 0;
        for (ApplicationNotification notification : candidates) {
            if (deliver(notification)) {
                sent++;
            }
        }
        return sent;
    }

    private boolean deliver(ApplicationNotification notification) {
        Instant now = clock.instant();
        InstitutionApplicationCycle cycle = cycleRepository.findById(notification.getCycleId()).orElse(null);
        if (cycle == null || cycle.getDateClassification() != DateClassification.VERIFIED
                || cycle.getVerificationStatus() != VerificationStatus.VERIFIED) {
            cancel(notification, "The cycle is no longer officially verified.", now);
            return false;
        }
        InstitutionFollow follow = followRepository
                .findByUserIdAndInstitutionId(notification.getUserId(), notification.getInstitutionId())
                .orElse(null);
        if (follow == null || follow.getUnsubscribedAt() != null) {
            cancel(notification, "The user no longer follows this institution.", now);
            return false;
        }
        if (NotificationEventSupport.isClosingEvent(notification.getEventType())
                && !follow.isClosingReminders()) {
            cancel(notification, "The user turned off closing reminders.", now);
            return false;
        }
        if (ApplicationNotification.EventType.OPENED.name().equals(notification.getEventType())
                && !follow.isSchoolOpenNotifications()) {
            cancel(notification, "The user turned off opening notifications.", now);
            return false;
        }
        String currentDeadlineKey = deadlineKey(cycle);
        if (!notification.getEventKey().endsWith(":" + currentDeadlineKey + ":" + notification.getUserId())) {
            cancel(notification, "The official deadline changed. This reminder is out of date.", now);
            return false;
        }
        ZonedDateTime deadline = ApplicationStatusService.deadline(
                cycle.getClosingDate(), cycle.getClosingTime(), SOUTH_AFRICA);
        if (deadline == null || !ZonedDateTime.now(clock).isBefore(deadline)) {
            cancel(notification, "The official deadline has passed.", now);
            return false;
        }
        User user = userRepository.findById(notification.getUserId()).orElse(null);
        Institution institution = institutionRepository.findById(notification.getInstitutionId()).orElse(null);
        if (user == null || user.getEmail() == null || institution == null) {
            cancel(notification, "The recipient or institution is no longer available.", now);
            return false;
        }
        Map<String, String> values = emailValues(user, institution, cycle, follow, notification, deadline);
        String template = NotificationEventSupport.templateFor(notification.getEventType());
        String subject = NotificationEventSupport.subjectFor(notification.getEventType(), institution.getName());
        boolean delivered = emailService.sendApplicationNotificationEmail(
                user.getEmail(), subject, template, values);
        notification.setAttempts(notification.getAttempts() + 1);
        notification.setUpdatedAt(now);
        if (delivered) {
            notification.setStatus(ApplicationNotification.Status.SENT.name());
            notification.setSentAt(now);
            notification.setLastError(null);
        } else {
            notification.setStatus(ApplicationNotification.Status.FAILED.name());
            notification.setLastError("Email delivery failed. It will be retried.");
        }
        notificationRepository.save(notification);
        return delivered;
    }

    private void cancel(ApplicationNotification notification, String reason, Instant now) {
        notification.setStatus(ApplicationNotification.Status.CANCELLED.name());
        notification.setLastError(reason);
        notification.setUpdatedAt(now);
        notificationRepository.save(notification);
    }

    private Map<String, String> emailValues(User user, Institution institution,
                                            InstitutionApplicationCycle cycle, InstitutionFollow follow,
                                            ApplicationNotification notification, ZonedDateTime deadline) {
        Map<String, String> values = new HashMap<>();
        values.put("name", user.getName() == null || user.getName().isBlank() ? "there" : user.getName());
        values.put("institutionName", institution.getName());
        values.put("academicYear", String.valueOf(cycle.getAcademicYear()));
        values.put("intake", intakeLabel(cycle.getIntake()));
        values.put("programmeLine", programmeLine(cycle));
        values.put("closingLine", closingLine(cycle, deadline));
        String url = ApplicationAvailabilityService.isValidApplicationUrl(cycle.getApplicationUrl())
                ? cycle.getApplicationUrl()
                : ApplicationAvailabilityService.isValidApplicationUrl(institution.getApplicationUrl())
                        ? institution.getApplicationUrl() : institution.getOfficialAdmissionsUrl();
        values.put("applicationUrl", url == null ? "" : url);
        values.put("unsubscribeUrl", emailService.unsubscribeUrl(follow.getUnsubscribeToken()));
        NotificationEventSupport.putClosingCopy(notification.getEventType(), values, institution.getName());
        return values;
    }

    private static String intakeLabel(String intake) {
        if (intake == null) return "Main";
        return switch (intake.toUpperCase(Locale.ROOT)) {
            case "MAIN" -> "Main";
            case "MIDYEAR" -> "Mid-year";
            case "LATE" -> "Late";
            case "POSTGRADUATE" -> "Postgraduate";
            default -> intake;
        };
    }

    private static String programmeLine(InstitutionApplicationCycle cycle) {
        List<String> parts = new ArrayList<>();
        if (cycle.getProgrammeName() != null && !cycle.getProgrammeName().isBlank()) {
            parts.add(cycle.getProgrammeName());
        }
        if (cycle.getFaculty() != null && !cycle.getFaculty().isBlank()) {
            parts.add(cycle.getFaculty() + " faculty");
        }
        if (cycle.getCampus() != null && !cycle.getCampus().isBlank()) {
            parts.add(cycle.getCampus() + " campus");
        }
        return parts.isEmpty() ? "Institution-wide" : String.join(", ", parts);
    }

    public static String closingLine(InstitutionApplicationCycle cycle, ZonedDateTime deadline) {
        if (cycle.getClosingDate() == null) {
            return "Not stated";
        }
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
        String base = cycle.getClosingDate().format(dateFormatter);
        if (cycle.getClosingTime() != null) {
            base += " at " + cycle.getClosingTime().format(DateTimeFormatter.ofPattern("HH:mm"));
        }
        return base + " (South African time)";
    }

    public static String deadlineKey(InstitutionApplicationCycle cycle) {
        if (cycle.getClosingDate() == null) {
            return "NONE";
        }
        return cycle.getClosingDate() + (cycle.getClosingTime() != null ? "T" + cycle.getClosingTime() : "");
    }

    @Transactional(readOnly = true)
    public List<ApplicationNotificationDTO> historyForUser(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(notification -> {
                    ApplicationNotificationDTO dto = new ApplicationNotificationDTO();
                    dto.setId(notification.getId());
                    dto.setInstitutionId(notification.getInstitutionId());
                    dto.setInstitutionName(institutionRepository.findById(notification.getInstitutionId())
                            .map(Institution::getName).orElse("Unknown institution"));
                    dto.setCycleId(notification.getCycleId());
                    dto.setEventType(notification.getEventType());
                    dto.setStatus(notification.getStatus());
                    dto.setScheduledFor(notification.getScheduledFor());
                    dto.setSentAt(notification.getSentAt());
                    dto.setCreatedAt(notification.getCreatedAt());
                    return dto;
                })
                .toList();
    }

    private static final class NotificationEventSupport {
        static boolean isClosingEvent(String eventType) {
            return "CLOSING_14".equals(eventType) || "CLOSING_7".equals(eventType)
                    || "CLOSING_1".equals(eventType);
        }

        static String templateFor(String eventType) {
            if ("OPENED".equals(eventType)) return "application-opened";
            if ("DEADLINE_CHANGED".equals(eventType)) return "application-deadline-changed";
            return "application-closing";
        }

        static String subjectFor(String eventType, String institutionName) {
            if ("OPENED".equals(eventType)) return "Applications are open: " + institutionName;
            if ("CLOSING_14".equals(eventType)) return "14 days left to apply: " + institutionName;
            if ("CLOSING_7".equals(eventType)) return "7 days left to apply: " + institutionName;
            if ("CLOSING_1".equals(eventType)) return "Final reminder: " + institutionName + " applications close soon";
            if ("DEADLINE_CHANGED".equals(eventType)) return "Application deadline changed: " + institutionName;
            return "FuturePath application update";
        }

        static void putClosingCopy(String eventType, Map<String, String> values, String institutionName) {
            switch (eventType) {
                case "OPENED" -> {
                    values.put("eventTitle", "Applications are officially open");
                    values.put("eventLine", institutionName + " has officially opened applications.");
                }
                case "CLOSING_14" -> {
                    values.put("eventTitle", "14 days left to apply");
                    values.put("eventLine", "Applications to " + institutionName + " close in 14 days.");
                }
                case "CLOSING_7" -> {
                    values.put("eventTitle", "7 days left to apply");
                    values.put("eventLine", "Applications to " + institutionName + " close in 7 days.");
                }
                case "CLOSING_1" -> {
                    values.put("eventTitle", "Final reminder: applications close soon");
                    values.put("eventLine", "Applications to " + institutionName + " close within 1 day.");
                }
                case "DEADLINE_CHANGED" -> {
                    values.put("eventTitle", "Official application deadline changed");
                    values.put("eventLine", institutionName + " has announced a new application deadline.");
                }
                default -> {
                    values.put("eventTitle", "FuturePath application update");
                    values.put("eventLine", "An application update is available.");
                }
            }
        }
    }
}
