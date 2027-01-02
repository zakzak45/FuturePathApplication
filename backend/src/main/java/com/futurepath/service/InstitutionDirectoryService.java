package com.futurepath.service;

import com.futurepath.dto.InstitutionCycleDTO;
import com.futurepath.dto.InstitutionDirectoryEntry;
import com.futurepath.dto.InstitutionDirectoryResponse;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InstitutionDirectoryService {

    private final InstitutionRepository institutionRepository;
    private final InstitutionApplicationCycleRepository cycleRepository;
    private final InstitutionCycleService cycleService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public InstitutionDirectoryResponse search(
            String query, Institution.InstitutionType type, String province, String status,
            Integer intakeYear, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be non-negative and size must be between 1 and 100.");
        }
        String normalizedQuery = normalizeSearch(query);
        String normalizedProvince = province == null ? "" : province.trim();
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        LocalDate today = LocalDate.now(clock);

        List<Institution> publicInstitutions = institutionRepository.findAll().stream()
                .filter(institution -> isPublicDirectoryInstitution(institution.getType()))
                .toList();
        Set<Long> publicInstitutionIds = publicInstitutions.stream()
                .map(Institution::getId)
                .collect(Collectors.toSet());
        List<Institution> institutions = publicInstitutions.stream()
                .filter(institution -> normalizedQuery.isEmpty() || matchesSearch(institution, normalizedQuery))
                .filter(institution -> type == null || institution.getType() == type)
                .filter(institution -> normalizedProvince.isEmpty()
                        || normalizedProvince.equalsIgnoreCase(institution.getProvince()))
                .toList();

        List<InstitutionApplicationCycle> activeCycles =
                cycleRepository.findByArchivedFalseAndOwnerTypeOrderByOpeningDateAsc(
                        InstitutionApplicationCycle.OwnerType.INSTITUTION);
        List<Integer> availableIntakeYears = activeCycles.stream()
                .filter(cycle -> cycle.getInstitution() != null
                        && publicInstitutionIds.contains(cycle.getInstitution().getId()))
                .map(InstitutionApplicationCycle::getIntakeYear)
                .distinct()
                .sorted()
                .toList();
        Set<String> officialScopes = activeCycles.stream()
                .filter(cycle -> cycle.getApplicationYear() == today.getYear())
                .map(this::scope)
                .collect(Collectors.toSet());
        Map<Long, List<InstitutionApplicationCycle>> cyclesByInstitution = activeCycles.stream()
                .filter(cycle -> cycle.getInstitution() != null)
                .collect(Collectors.groupingBy(cycle -> cycle.getInstitution().getId()));

        List<InstitutionDirectoryEntry> filtered = institutions.stream()
                .map(institution -> toEntry(institution, cyclesByInstitution.getOrDefault(institution.getId(), List.of()),
                        officialScopes))
                .filter(entry -> intakeYear == null || entry.cycles().stream()
                        .anyMatch(cycle -> cycle.intakeYear() == intakeYear))
                .filter(entry -> normalizedStatus.isEmpty() || entry.cycles().stream()
                        .anyMatch(cycle -> statusMatches(cycle.status(), normalizedStatus)))
                .sorted(Comparator.comparing(InstitutionDirectoryEntry::name, String.CASE_INSENSITIVE_ORDER))
                .toList();

        int from = Math.toIntExact(Math.min((long) page * size, filtered.size()));
        int to = Math.min(from + size, filtered.size());
        List<InstitutionDirectoryEntry> content = filtered.subList(from, to);
        long openCount = filtered.stream().filter(entry -> hasStatus(entry, "OPEN")).count();
        long openingSoonCount = filtered.stream().filter(entry -> hasStatus(entry, "OPENING_SOON")).count();
        long closedCount = filtered.stream().filter(entry -> hasStatus(entry, "CLOSED")).count();
        return new InstitutionDirectoryResponse(content, page, size, filtered.size(),
                (int) Math.ceil((double) filtered.size() / size), filtered.size(), openCount,
                openingSoonCount, closedCount, availableIntakeYears);
    }

    private boolean matchesSearch(Institution institution, String normalizedQuery) {
        String searchable = Stream.of(institution.getName(), institution.getCode(),
                        institution.getCity(), institution.getProvince())
                .filter(Objects::nonNull)
                .collect(Collectors.joining(" "));
        String normalizedText = normalizeSearch(searchable);
        return Arrays.stream(normalizedQuery.split(" "))
                .allMatch(normalizedText::contains);
    }

    private String normalizeSearch(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private InstitutionDirectoryEntry toEntry(
            Institution institution, List<InstitutionApplicationCycle> cycles, Set<String> officialScopes) {
        List<InstitutionCycleDTO> cycleDtos = cycles.stream()
                .map(cycle -> cycleService.toDto(cycle, isExpected(cycle, officialScopes)))
                .sorted(cycleService.cycleOrder())
                .toList();
        return new InstitutionDirectoryEntry(institution.getId(), institution.getName(), institution.getCode(),
                institution.getType(), institution.getProvince(), institution.getCity(), institution.getWebsiteUrl(),
                institution.getApplicationUrl(), institution.getApplicationPortalName(),
                institution.getOfficialAdmissionsUrl(), cycleDtos,
                cycleDtos.isEmpty() ? null : cycleDtos.getFirst());
    }

    private boolean isExpected(InstitutionApplicationCycle cycle, Set<String> officialScopes) {
        return cycle.getApplicationYear() == LocalDate.now(clock).getYear() - 1
                && cycle.getOpeningDate() != null && !officialScopes.contains(scope(cycle));
    }

    private String scope(InstitutionApplicationCycle cycle) {
        return cycle.getOwnerKey() + ":" + cycle.getCycleType();
    }

    private boolean hasStatus(InstitutionDirectoryEntry entry, String suffix) {
        return entry.cycles().stream().anyMatch(cycle -> cycle.status().endsWith(suffix));
    }

    private boolean statusMatches(String cycleStatus, String selectedStatus) {
        return cycleStatus.equals(selectedStatus) || cycleStatus.equals("EXPECTED_" + selectedStatus);
    }

    private boolean isPublicDirectoryInstitution(Institution.InstitutionType type) {
        return switch (type) {
            case UNIVERSITY, TRADITIONAL_UNIVERSITY, COMPREHENSIVE_UNIVERSITY,
                    UNIVERSITY_OF_TECHNOLOGY, PUBLIC_TVET_COLLEGE,
                    OTHER_PUBLIC_TERTIARY_INSTITUTION -> true;
            default -> false;
        };
    }
}
