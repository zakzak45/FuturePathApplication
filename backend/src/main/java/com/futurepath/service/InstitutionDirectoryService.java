package com.futurepath.service;

import com.futurepath.dto.InstitutionCycleDTO;
import com.futurepath.dto.InstitutionDirectoryEntry;
import com.futurepath.dto.InstitutionDirectoryResponse;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InstitutionDirectoryService {

    private static final int MAX_FUZZY_CANDIDATES = 250;
    private static final List<Institution.InstitutionType> PUBLIC_TYPES = List.of(
            Institution.InstitutionType.UNIVERSITY,
            Institution.InstitutionType.TRADITIONAL_UNIVERSITY,
            Institution.InstitutionType.COMPREHENSIVE_UNIVERSITY,
            Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY,
            Institution.InstitutionType.TVET_COLLEGE,
            Institution.InstitutionType.PUBLIC_TVET_COLLEGE,
            Institution.InstitutionType.OTHER_PUBLIC_TERTIARY_INSTITUTION);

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
        List<String> queryTokens = tokens(normalizedQuery);
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        String normalizedProvince = province == null || province.isBlank()
                ? null : province.trim().toLowerCase(Locale.ROOT);
        int targetIntakeYear = LocalDate.now(clock).getYear() + 1;
        int displayIntakeYear = intakeYear == null ? targetIntakeYear : intakeYear;

        List<InstitutionApplicationCycle> activeCycles =
                cycleRepository.findByArchivedFalseAndOwnerTypeOrderByOpeningDateAsc(
                        InstitutionApplicationCycle.OwnerType.INSTITUTION);
        Map<Long, List<InstitutionCycleDTO>> cyclesByInstitution = cycleDtosByInstitution(activeCycles);
        Set<Integer> intakeYears = new TreeSet<>(activeCycles.stream()
                .filter(cycle -> cycle.getInstitution() != null
                        && PUBLIC_TYPES.contains(cycle.getInstitution().getType()))
                .map(InstitutionApplicationCycle::getIntakeYear)
                .collect(Collectors.toSet()));
        intakeYears.add(targetIntakeYear);
        List<Integer> availableIntakeYears = List.copyOf(intakeYears);

        Set<Long> cycleFilteredIds = cycleFilteredIds(cyclesByInstitution, normalizedStatus, intakeYear);
        if (cycleFilteredIds != null && normalizedStatus.isEmpty() && intakeYear == targetIntakeYear) {
            cycleFilteredIds.addAll(institutionRepository.findPublicInstitutionIdsWithoutCycleForIntakeYear(
                    PUBLIC_TYPES, targetIntakeYear));
        }
        Specification<Institution> baseSpec = directorySpecification(
                normalizedQuery, type, normalizedProvince);
        Specification<Institution> filteredSpec = withIds(baseSpec, cycleFilteredIds);

        if (!normalizedQuery.isEmpty() && institutionRepository.count(baseSpec) == 0) {
            return fuzzySearch(queryTokens, type, normalizedProvince, cycleFilteredIds,
                    normalizedStatus, intakeYear, cyclesByInstitution, availableIntakeYears,
                    displayIntakeYear, targetIntakeYear, page, size);
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<Institution> matches = institutionRepository.findAll(filteredSpec, pageable);
        List<InstitutionDirectoryEntry> entries = matches.getContent().stream()
                .map(institution -> toEntry(institution, cyclesByInstitution, displayIntakeYear))
                .toList();
        long openCount = countForStatus(baseSpec, cycleFilteredIds, cyclesByInstitution, "OPEN", intakeYear);
        long openingSoonCount = countForStatus(
                baseSpec, cycleFilteredIds, cyclesByInstitution, "OPENING_SOON", intakeYear);
        long closedCount = countForStatus(baseSpec, cycleFilteredIds, cyclesByInstitution, "CLOSED", intakeYear);

        return new InstitutionDirectoryResponse(entries, page, size, matches.getTotalElements(),
                matches.getTotalPages(), matches.getTotalElements(), openCount, openingSoonCount,
                closedCount, availableIntakeYears, targetIntakeYear);
    }

    private Specification<Institution> directorySpecification(
            String normalizedQuery, Institution.InstitutionType type, String province) {
        List<Institution.InstitutionType> selectedTypes = typesFor(type);
        List<String> queryTokens = tokens(normalizedQuery);
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(selectedTypes.isEmpty()
                    ? builder.disjunction()
                    : root.get("type").in(selectedTypes));

            if (province != null) {
                predicates.add(builder.equal(builder.lower(root.get("province")), province));
            }

            for (String token : queryTokens) {
                List<Predicate> fieldMatches = List.of(
                        textPredicate(root, builder, "name", token),
                        textPredicate(root, builder, "code", token),
                        textPredicate(root, builder, "city", token),
                        textPredicate(root, builder, "province", token));
                predicates.add(builder.or(fieldMatches.toArray(Predicate[]::new)));
            }

            if (!normalizedQuery.isEmpty() && query.getResultType() != Long.class) {
                Expression<Integer> relevance = relevanceRank(root, builder, normalizedQuery);
                query.orderBy(builder.asc(relevance), builder.asc(builder.lower(root.get("name"))));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private Predicate textPredicate(
            Root<Institution> root, CriteriaBuilder builder, String fieldName, String token) {
        Expression<String> value = builder.lower(root.get(fieldName));
        if (token.length() == 1) {
            return builder.equal(value, token);
        }
        return builder.like(value, "%" + escapeLike(token) + "%", '\\');
    }

    private Expression<Integer> relevanceRank(
            Root<Institution> root, CriteriaBuilder builder, String normalizedQuery) {
        CriteriaBuilder.Case<Integer> rank = builder.selectCase();
        Expression<String> name = builder.lower(root.get("name"));
        Expression<String> code = builder.lower(root.get("code"));
        rank.when(builder.equal(name, normalizedQuery), 0)
                .when(builder.equal(code, normalizedQuery), 1)
                .when(builder.like(name, escapeLike(normalizedQuery) + "%", '\\'), 2)
                .when(builder.like(code, escapeLike(normalizedQuery) + "%", '\\'), 3);
        return rank.otherwise(4);
    }

    private Specification<Institution> withIds(
            Specification<Institution> specification, Set<Long> institutionIds) {
        if (institutionIds == null) {
            return specification;
        }
        return specification.and((root, query, builder) -> institutionIds.isEmpty()
                ? builder.disjunction()
                : root.get("id").in(institutionIds));
    }

    private List<Institution.InstitutionType> typesFor(Institution.InstitutionType type) {
        if (type == null) {
            return PUBLIC_TYPES;
        }
        return switch (type) {
            case UNIVERSITY -> List.of(
                    Institution.InstitutionType.UNIVERSITY,
                    Institution.InstitutionType.TRADITIONAL_UNIVERSITY,
                    Institution.InstitutionType.COMPREHENSIVE_UNIVERSITY);
            case TVET_COLLEGE -> List.of(
                    Institution.InstitutionType.TVET_COLLEGE,
                    Institution.InstitutionType.PUBLIC_TVET_COLLEGE);
            case UNIVERSITY_OF_TECHNOLOGY, OTHER_PUBLIC_TERTIARY_INSTITUTION ->
                    List.of(type);
            default -> PUBLIC_TYPES.contains(type) ? List.of(type) : List.of();
        };
    }

    private Map<Long, List<InstitutionCycleDTO>> cycleDtosByInstitution(
            List<InstitutionApplicationCycle> cycles) {
        Comparator<InstitutionCycleDTO> cycleOrder = cycleService.cycleOrder();
        Map<Long, List<InstitutionCycleDTO>> result = new HashMap<>();
        for (InstitutionApplicationCycle cycle : cycles) {
            if (cycle.getInstitution() == null) {
                continue;
            }
            result.computeIfAbsent(cycle.getInstitution().getId(), ignored -> new ArrayList<>())
                    .add(cycleService.toDto(cycle));
        }
        result.replaceAll((id, institutionCycles) -> institutionCycles.stream()
                .sorted(cycleOrder)
                .toList());
        return result;
    }

    private Set<Long> cycleFilteredIds(
            Map<Long, List<InstitutionCycleDTO>> cyclesByInstitution, String status, Integer intakeYear) {
        if (status.isEmpty() && intakeYear == null) {
            return null;
        }
        return cyclesByInstitution.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(cycle ->
                        (intakeYear == null || cycle.intakeYear() == intakeYear)
                                && (status.isEmpty() || statusMatches(cycle.status(), status))))
                .map(Map.Entry::getKey)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private long countForStatus(
            Specification<Institution> baseSpec,
            Set<Long> cycleFilteredIds,
            Map<Long, List<InstitutionCycleDTO>> cyclesByInstitution,
            String status,
            Integer intakeYear) {
        Set<Long> statusIds = cyclesByInstitution.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(cycle ->
                        (intakeYear == null || cycle.intakeYear() == intakeYear)
                                && statusMatches(cycle.status(), status)))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        return institutionRepository.count(withIds(withIds(baseSpec, cycleFilteredIds), statusIds));
    }

    private boolean statusMatches(String cycleStatus, String selectedStatus) {
        return cycleStatus.equals(selectedStatus) || cycleStatus.equals("EXPECTED_" + selectedStatus);
    }

    private InstitutionDirectoryEntry toEntry(
            Institution institution,
            Map<Long, List<InstitutionCycleDTO>> cyclesByInstitution,
            int displayIntakeYear) {
        List<InstitutionCycleDTO> cycles = cyclesByInstitution.getOrDefault(institution.getId(), List.of());
        InstitutionCycleDTO relevantCycle = cycles.stream()
                .filter(cycle -> cycle.intakeYear() == displayIntakeYear)
                .findFirst()
                .orElse(null);
        return new InstitutionDirectoryEntry(institution.getId(), institution.getName(), institution.getCode(),
                institution.getType(), institution.getProvince(), institution.getCity(), institution.getWebsiteUrl(),
                institution.getApplicationUrl(), institution.getApplicationPortalName(),
                institution.getOfficialAdmissionsUrl(), cycles, relevantCycle);
    }

    private InstitutionDirectoryResponse fuzzySearch(
            List<String> queryTokens,
            Institution.InstitutionType type,
            String province,
            Set<Long> cycleFilteredIds,
            String status,
            Integer intakeYear,
            Map<Long, List<InstitutionCycleDTO>> cyclesByInstitution,
            List<Integer> availableIntakeYears,
            int displayIntakeYear,
            int targetIntakeYear,
            int page,
            int size) {
        Specification<Institution> candidatesSpec = directorySpecification("", type, province);
        List<ScoredInstitution> scoredCandidates = institutionRepository.findAll(
                        candidatesSpec,
                        PageRequest.of(0, MAX_FUZZY_CANDIDATES, Sort.by(Sort.Order.asc("name"))))
                .getContent().stream()
                .map(institution -> new ScoredInstitution(institution, fuzzyScore(institution, queryTokens)))
                .filter(candidate -> candidate.score() >= 0)
                .sorted(Comparator.comparingDouble(ScoredInstitution::score).reversed()
                        .thenComparing(candidate -> candidate.institution().getName(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<ScoredInstitution> filtered = scoredCandidates.stream()
                .filter(candidate -> cycleFilteredIds == null
                        || cycleFilteredIds.contains(candidate.institution().getId()))
                .toList();
        long openCount = countFuzzyStatus(filtered, cyclesByInstitution, "OPEN", intakeYear);
        long openingSoonCount = countFuzzyStatus(filtered, cyclesByInstitution, "OPENING_SOON", intakeYear);
        long closedCount = countFuzzyStatus(filtered, cyclesByInstitution, "CLOSED", intakeYear);
        int from = Math.toIntExact(Math.min((long) page * size, filtered.size()));
        int to = Math.min(from + size, filtered.size());
        List<InstitutionDirectoryEntry> entries = filtered.subList(from, to).stream()
                .map(candidate -> toEntry(candidate.institution(), cyclesByInstitution, displayIntakeYear))
                .toList();
        int totalPages = (int) Math.ceil((double) filtered.size() / size);
        return new InstitutionDirectoryResponse(entries, page, size, filtered.size(), totalPages,
                filtered.size(), openCount, openingSoonCount, closedCount, availableIntakeYears,
                targetIntakeYear);
    }

    private long countFuzzyStatus(
            List<ScoredInstitution> institutions,
            Map<Long, List<InstitutionCycleDTO>> cyclesByInstitution,
            String status,
            Integer intakeYear) {
        return institutions.stream()
                .filter(candidate -> cyclesByInstitution.getOrDefault(
                        candidate.institution().getId(), List.of()).stream()
                        .anyMatch(cycle -> (intakeYear == null || cycle.intakeYear() == intakeYear)
                                && statusMatches(cycle.status(), status)))
                .count();
    }

    private double fuzzyScore(Institution institution, List<String> queryTokens) {
        List<String> institutionTokens = tokens(normalizeSearch(String.join(" ",
                institution.getName(), institution.getCode(),
                institution.getCity() == null ? "" : institution.getCity(),
                institution.getProvince() == null ? "" : institution.getProvince())));
        int totalDistance = 0;
        int totalLength = 0;
        for (String queryToken : queryTokens) {
            int closestDistance = Integer.MAX_VALUE;
            int closestLength = queryToken.length();
            for (String candidateToken : institutionTokens) {
                int distance = levenshteinDistance(queryToken, candidateToken);
                if (distance < closestDistance) {
                    closestDistance = distance;
                    closestLength = Math.max(queryToken.length(), candidateToken.length());
                }
            }
            if (closestDistance > allowedEditDistance(queryToken.length())) {
                return -1;
            }
            totalDistance += closestDistance;
            totalLength += closestLength;
        }
        return totalLength == 0 ? 0 : 1.0 - (double) totalDistance / totalLength;
    }

    private int allowedEditDistance(int tokenLength) {
        if (tokenLength < 4) {
            return 0;
        }
        return tokenLength < 8 ? 1 : 2;
    }

    private int levenshteinDistance(String first, String second) {
        int[] previous = new int[second.length() + 1];
        int[] current = new int[second.length() + 1];
        for (int j = 0; j <= second.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= first.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= second.length(); j++) {
                int substitutionCost = first.charAt(i - 1) == second.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1),
                        previous[j - 1] + substitutionCost);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[second.length()];
    }

    private String scope(InstitutionApplicationCycle cycle) {
        return cycle.getOwnerKey() + ":" + cycle.getCycleType();
    }

    private List<String> tokens(String value) {
        if (value.isBlank()) {
            return List.of();
        }
        return List.of(value.split(" "));
    }

    private String normalizeSearch(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("\\s+", " ");
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private record ScoredInstitution(Institution institution, double score) {}
}
