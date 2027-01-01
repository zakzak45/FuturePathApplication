package com.futurepath.service;

import com.futurepath.dto.ApplicationCycleDTO;
import com.futurepath.dto.ApplicationCycleRequest;
import com.futurepath.dto.AdmissionsCalendarEntryRequest;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionApplicationCycle.DateClassification;
import com.futurepath.entity.InstitutionApplicationCycle.VerificationStatus;
import com.futurepath.repository.ApplicationDateHistoryRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationCycleServiceTest {

    @Mock private InstitutionApplicationCycleRepository cycleRepository;
    @Mock private InstitutionRepository institutionRepository;
    @Mock private InstitutionCourseRepository courseRepository;
    @Mock private ApplicationDateHistoryRepository historyRepository;
    private RecordingNotificationService notificationService;

    private ApplicationCycleService service;
    private Institution institution;

    @BeforeEach
    void resetNotificationRecorder() {
        notificationService = new RecordingNotificationService();
    }

    private static final class RecordingNotificationService extends ApplicationNotificationService {
        boolean deadlineChanged;
        boolean cancelPending;

        RecordingNotificationService() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public void handleDeadlineChanged(InstitutionApplicationCycle cycle,
                                          java.time.LocalDate oldClosing, java.time.LocalTime oldTime) {
            deadlineChanged = true;
        }

        @Override
        public void cancelPendingForCycle(Long cycleId) {
            cancelPending = true;
        }
    }

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-01T08:00:00Z"), ZoneId.of("Africa/Johannesburg"));
        service = new ApplicationCycleService(cycleRepository, institutionRepository, courseRepository,
                historyRepository, notificationService, clock);
        institution = new Institution();
        institution.setId(1L);
        institution.setName("University of Johannesburg");
        institution.setCode("UJ");
        institution.setType(Institution.InstitutionType.UNIVERSITY);
        institution.setApplicationUrl("https://www.uj.ac.za/apply");
    }

    private ApplicationCycleRequest request(LocalDate opening, LocalDate closing,
                                            String classification, String verification) {
        ApplicationCycleRequest request = new ApplicationCycleRequest();
        request.setAcademicYear(2028);
        request.setIntake("MAIN");
        request.setOpeningDate(opening);
        request.setClosingDate(closing);
        request.setSourceUrl("https://www.uj.ac.za/admission-aid/new/");
        request.setApplicationUrl("https://www.uj.ac.za/apply");
        request.setDateClassification(classification);
        request.setVerificationStatus(verification);
        return request;
    }

    @Test
    void expectedCycleCanNeverBeSavedAsVerified() {
        when(institutionRepository.findById(1L)).thenReturn(Optional.of(institution));
        when(cycleRepository.existsByScopeKeyAndIdNot(any(), any())).thenReturn(false);
        when(cycleRepository.save(any(InstitutionApplicationCycle.class)))
                .thenAnswer(invocation -> {
                    InstitutionApplicationCycle cycle = invocation.getArgument(0);
                    cycle.setId(10L);
                    return cycle;
                });

        ApplicationCycleDTO dto = service.create(1L,
                request(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 10, 31), "EXPECTED", "VERIFIED"), 5L);

        ArgumentCaptor<InstitutionApplicationCycle> captor =
                ArgumentCaptor.forClass(InstitutionApplicationCycle.class);
        verify(cycleRepository).save(captor.capture());
        assertEquals(DateClassification.EXPECTED, captor.getValue().getDateClassification());
        assertEquals(VerificationStatus.UNVERIFIED, captor.getValue().getVerificationStatus());
        assertEquals(ApplicationStatusService.EXPECTED, dto.getStatus());
        verify(historyRepository).save(any());
    }

    @Test
    void verifyMovesExpectedCycleToVerifiedAndKeepsHistory() {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setId(11L);
        cycle.setInstitution(institution);
        cycle.setAcademicYear(2028);
        cycle.setIntake("MAIN");
        cycle.setOpeningDate(LocalDate.of(2027, 4, 1));
        cycle.setClosingDate(LocalDate.of(2027, 10, 31));
        cycle.setDateClassification(DateClassification.EXPECTED);
        cycle.setVerificationStatus(VerificationStatus.UNVERIFIED);
        cycle.setScopeKey("1|2028|main|0||");
        when(cycleRepository.findById(11L)).thenReturn(Optional.of(cycle));
        when(cycleRepository.save(any(InstitutionApplicationCycle.class))).thenAnswer(inv -> inv.getArgument(0));
        when(institutionRepository.save(any(Institution.class))).thenAnswer(inv -> inv.getArgument(0));

        ApplicationCycleRequest verifyRequest = new ApplicationCycleRequest();
        verifyRequest.setClosingDate(LocalDate.of(2027, 10, 29));
        verifyRequest.setReason("Official UJ announcement confirmed the cycle.");
        ApplicationCycleDTO dto = service.verify(11L, verifyRequest, 7L);

        assertEquals("VERIFIED", dto.getDateClassification());
        assertNotNull(dto.getStatus());
        verify(historyRepository).save(any());
        org.junit.jupiter.api.Assertions.assertTrue(notificationService.deadlineChanged);
        verify(institutionRepository).save(institution);
    }

    @Test
    void correctRequiresAReason() {
        ApplicationCycleRequest request = new ApplicationCycleRequest();
        request.setAcademicYear(2028);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.correct(11L, request, 7L));
        assertEquals("A reason is required to correct an application cycle", error.getMessage());
        verify(cycleRepository, never()).findById(any());
    }

    @Test
    void duplicateCycleScopeIsRejected() {
        when(institutionRepository.findById(1L)).thenReturn(Optional.of(institution));
        when(cycleRepository.existsByScopeKeyAndIdNot(any(), any())).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.create(1L,
                request(LocalDate.of(2027, 4, 1), LocalDate.of(2027, 10, 31), "EXPECTED", "UNVERIFIED"), 5L));
        verify(cycleRepository, never()).save(any());
    }

    @Test
    void unverifyKeepsDatesButStopsOpenStatus() {
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setId(12L);
        cycle.setInstitution(institution);
        cycle.setAcademicYear(2028);
        cycle.setIntake("MAIN");
        cycle.setOpeningDate(LocalDate.of(2027, 4, 1));
        cycle.setClosingDate(LocalDate.of(2027, 10, 31));
        cycle.setDateClassification(DateClassification.VERIFIED);
        cycle.setVerificationStatus(VerificationStatus.VERIFIED);
        when(cycleRepository.findById(12L)).thenReturn(Optional.of(cycle));
        when(cycleRepository.save(any(InstitutionApplicationCycle.class))).thenAnswer(inv -> inv.getArgument(0));

        ApplicationCycleDTO dto = service.unverify(12L, "Official source withdrawn.", 7L);

        assertEquals("UNVERIFIED", dto.getVerificationStatus());
        assertEquals(ApplicationStatusService.UNVERIFIED, dto.getStatus());
        verify(historyRepository).save(any());
    }

    @Test
    void calendarImportCreatesAnUnverifiedExpectedCycle() {
        when(institutionRepository.findByNameIgnoreCase("University of Johannesburg"))
                .thenReturn(Optional.of(institution));
        when(cycleRepository.findByScopeKey(anyString())).thenReturn(Optional.empty());
        when(cycleRepository.save(any(InstitutionApplicationCycle.class))).thenAnswer(invocation -> {
            InstitutionApplicationCycle cycle = invocation.getArgument(0);
            cycle.setId(21L);
            return cycle;
        });

        var summary = service.importExpectedCalendar(2027, List.of(new AdmissionsCalendarEntryRequest(
                "University of Johannesburg", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 31),
                "https://www.uj.ac.za/admission-aid/new/", null)));

        ArgumentCaptor<InstitutionApplicationCycle> captor =
                ArgumentCaptor.forClass(InstitutionApplicationCycle.class);
        verify(cycleRepository).save(captor.capture());
        InstitutionApplicationCycle imported = captor.getValue();
        assertEquals(2027, imported.getAcademicYear());
        assertEquals(LocalDate.of(2026, 4, 1), imported.getOpeningDate());
        assertEquals(DateClassification.UNVERIFIED, imported.getDateClassification());
        assertEquals(VerificationStatus.UNVERIFIED, imported.getVerificationStatus());
        assertEquals(1, summary.get("created"));
        verify(historyRepository).save(any());
    }

    @Test
    void calendarImportDoesNotOverwriteAnOfficiallyVerifiedCycle() {
        InstitutionApplicationCycle existing = new InstitutionApplicationCycle();
        existing.setId(22L);
        existing.setInstitution(institution);
        existing.setAcademicYear(2027);
        existing.setIntake("MAIN");
        existing.setOpeningDate(LocalDate.of(2026, 4, 2));
        existing.setClosingDate(LocalDate.of(2026, 10, 31));
        existing.setDateClassification(DateClassification.VERIFIED);
        existing.setVerificationStatus(VerificationStatus.VERIFIED);
        when(institutionRepository.findByNameIgnoreCase("University of Johannesburg"))
                .thenReturn(Optional.of(institution));
        when(cycleRepository.findByScopeKey(anyString())).thenReturn(Optional.of(existing));

        var summary = service.importExpectedCalendar(2027, List.of(new AdmissionsCalendarEntryRequest(
                "University of Johannesburg", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 10, 30),
                "https://www.uj.ac.za/admission-aid/new/", null)));

        assertEquals(LocalDate.of(2026, 4, 2), existing.getOpeningDate());
        assertEquals(1, summary.get("skippedVerified"));
        verify(cycleRepository, never()).save(any());
    }

    @Test
    void officialCycleSyncRetainsAnExistingOpeningDateWhenThePageOnlyConfirmsClosing() {
        InstitutionApplicationCycle existing = new InstitutionApplicationCycle();
        existing.setId(23L);
        existing.setInstitution(institution);
        existing.setAcademicYear(2027);
        existing.setIntake("MAIN");
        existing.setOpeningDate(LocalDate.of(2026, 4, 1));
        existing.setClosingDate(LocalDate.of(2026, 9, 30));
        existing.setDateClassification(DateClassification.EXPECTED);
        existing.setVerificationStatus(VerificationStatus.UNVERIFIED);
        when(cycleRepository.findByScopeKey(anyString())).thenReturn(Optional.of(existing));
        when(cycleRepository.save(any(InstitutionApplicationCycle.class))).thenAnswer(inv -> inv.getArgument(0));
        when(institutionRepository.save(any(Institution.class))).thenAnswer(inv -> inv.getArgument(0));

        boolean changed = service.syncOfficialCycle(institution, 2027, null,
                LocalDate.of(2026, 10, 1), "https://www.uj.ac.za/admission-aid/new/", null);

        assertEquals(LocalDate.of(2026, 4, 1), existing.getOpeningDate());
        assertEquals(LocalDate.of(2026, 10, 1), existing.getClosingDate());
        assertEquals(DateClassification.VERIFIED, existing.getDateClassification());
        org.junit.jupiter.api.Assertions.assertTrue(changed);
        verify(historyRepository).save(any());
    }

    @Test
    void officialCycleSyncRejectsAClosingDateBeforeTheExistingOpening() {
        InstitutionApplicationCycle existing = new InstitutionApplicationCycle();
        existing.setId(24L);
        existing.setInstitution(institution);
        existing.setAcademicYear(2027);
        existing.setIntake("MAIN");
        existing.setOpeningDate(LocalDate.of(2026, 4, 1));
        existing.setClosingDate(LocalDate.of(2026, 9, 30));
        when(cycleRepository.findByScopeKey(anyString())).thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class, () -> service.syncOfficialCycle(
                institution, 2027, null, LocalDate.of(2026, 3, 31),
                "https://www.uj.ac.za/admission-aid/new/", null));

        assertEquals(LocalDate.of(2026, 9, 30), existing.getClosingDate());
        verify(cycleRepository, never()).save(any());
    }
}
