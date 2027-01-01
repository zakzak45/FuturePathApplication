package com.futurepath.service;

import com.futurepath.config.InstitutionRegistry;
import com.futurepath.entity.Institution;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Imports the curated institution registry in phases: first public TVET colleges,
 * then registered private institutions. Duplicates are detected by code and by
 * normalised name. Official links are validated as http/https URLs. Existing
 * institution records keep their IDs and admin-corrected fields.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InstitutionRegistryImportService {

    private final InstitutionRepository institutionRepository;

    @Transactional
    public Map<String, Object> importRegistry() {
        Map<String, Institution> byCode = new HashMap<>();
        Map<String, Institution> byName = new HashMap<>();
        for (Institution institution : institutionRepository.findAll()) {
            if (institution.getCode() != null) {
                byCode.put(institution.getCode().trim().toUpperCase(Locale.ROOT), institution);
            }
            if (institution.getName() != null) {
                byName.put(normalizeName(institution.getName()), institution);
            }
        }

        List<Map<String, Object>> phaseSummaries = new ArrayList<>();
        Map<String, Object> tvetSummary = importPhase("PUBLIC_TVET_COLLEGE", InstitutionRegistry.tvet(), byCode, byName);
        Map<String, Object> privateSummary = importPhase("REGISTERED_PRIVATE_HIGHER_EDUCATION",
                InstitutionRegistry.privateInstitutions(), byCode, byName);
        phaseSummaries.add(tvetSummary);
        phaseSummaries.add(privateSummary);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("phases", phaseSummaries);
        summary.put("totalTvet", InstitutionRegistry.tvet().size());
        summary.put("totalPrivate", InstitutionRegistry.privateInstitutions().size());
        summary.put("created", sum(tvetSummary, "created") + sum(privateSummary, "created"));
        summary.put("updated", sum(tvetSummary, "updated") + sum(privateSummary, "updated"));
        summary.put("skippedDuplicates", sum(tvetSummary, "skippedDuplicates") + sum(privateSummary, "skippedDuplicates"));
        summary.put("invalidLinks", sum(tvetSummary, "invalidLinks") + sum(privateSummary, "invalidLinks"));
        summary.put("missingOfficialLink", sum(tvetSummary, "missingOfficialLink") + sum(privateSummary, "missingOfficialLink"));
        summary.put("pendingRegistrationReview",
                sum(tvetSummary, "pendingRegistrationReview") + sum(privateSummary, "pendingRegistrationReview"));
        log.info("Institution registry import: {}", summary);
        return summary;
    }

    private Map<String, Object> importPhase(String phaseName, List<InstitutionRegistry.Entry> entries,
                                            Map<String, Institution> byCode, Map<String, Institution> byName) {
        int created = 0;
        int updated = 0;
        int skippedDuplicates = 0;
        int invalidLinks = 0;
        int missingOfficialLink = 0;
        int pendingRegistrationReview = 0;
        List<String> invalidLinkDetails = new ArrayList<>();

        for (InstitutionRegistry.Entry entry : entries) {
            String code = entry.code().trim().toUpperCase(Locale.ROOT);
            String name = entry.name().trim();
            String normalizedName = normalizeName(name);

            Institution existing = byCode.get(code);
            if (existing == null) {
                Institution sameName = byName.get(normalizedName);
                if (sameName != null) {
                    // Same institution already exists under another code: never create a duplicate.
                    existing = sameName;
                    skippedDuplicates++;
                }
            }

            String websiteUrl = validUrl(entry.websiteUrl());
            String applicationUrl = validUrl(entry.applicationUrl());
            if (entry.websiteUrl() != null && websiteUrl == null) {
                invalidLinks++;
                invalidLinkDetails.add(entry.code() + " website");
            }
            if (entry.applicationUrl() != null && applicationUrl == null) {
                invalidLinks++;
                invalidLinkDetails.add(entry.code() + " application link");
            }
            if (websiteUrl == null && applicationUrl == null) {
                missingOfficialLink++;
            }
            if (!entry.registrationVerified()) {
                pendingRegistrationReview++;
            }

            if (existing == null) {
                Institution institution = new Institution();
                institution.setCode(uniqueCode(code, name, byCode));
                institution.setName(name);
                institution.setType(entry.type());
                institution.setProvince(entry.province());
                institution.setWebsiteUrl(websiteUrl);
                institution.setApplicationUrl(applicationUrl);
                institution.setOfficialAdmissionsUrl(applicationUrl != null ? applicationUrl : websiteUrl);
                institution.setRegistrationSourceUrl(entry.registrationSourceUrl());
                institution.setRegistrationVerified(entry.registrationVerified());
                Institution saved = institutionRepository.save(institution);
                byCode.put(saved.getCode(), saved);
                byName.put(normalizedName, saved);
                created++;
            } else {
                boolean changed = false;
                if (existing.getProvince() == null || existing.getProvince().isBlank()) {
                    existing.setProvince(entry.province());
                    changed = true;
                }
                if (existing.getWebsiteUrl() == null || existing.getWebsiteUrl().isBlank()) {
                    if (websiteUrl != null) {
                        existing.setWebsiteUrl(websiteUrl);
                        changed = true;
                    }
                }
                if (existing.getOfficialAdmissionsUrl() == null || existing.getOfficialAdmissionsUrl().isBlank()) {
                    String url = applicationUrl != null ? applicationUrl : websiteUrl;
                    if (url != null) {
                        existing.setOfficialAdmissionsUrl(url);
                        changed = true;
                    }
                }
                if (existing.getApplicationUrl() == null || existing.getApplicationUrl().isBlank()) {
                    if (applicationUrl != null) {
                        existing.setApplicationUrl(applicationUrl);
                        changed = true;
                    }
                }
                if (existing.getRegistrationSourceUrl() == null || existing.getRegistrationSourceUrl().isBlank()) {
                    existing.setRegistrationSourceUrl(entry.registrationSourceUrl());
                    changed = true;
                }
                if (entry.registrationVerified() && !existing.isRegistrationVerified()) {
                    existing.setRegistrationVerified(true);
                    changed = true;
                }
                // Existing records keep their type. University-of-technology reclassification
                // is an admin-reviewed action and is never done silently here.
                if (changed) {
                    institutionRepository.save(existing);
                    updated++;
                }
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("phase", phaseName);
        summary.put("total", entries.size());
        summary.put("created", created);
        summary.put("updated", updated);
        summary.put("skippedDuplicates", skippedDuplicates);
        summary.put("invalidLinks", invalidLinks);
        summary.put("invalidLinkDetails", invalidLinkDetails);
        summary.put("missingOfficialLink", missingOfficialLink);
        summary.put("pendingRegistrationReview", pendingRegistrationReview);
        return summary;
    }

    private String uniqueCode(String candidate, String name, Map<String, Institution> byCode) {
        if (!byCode.containsKey(candidate)) {
            return candidate;
        }
        Institution clash = byCode.get(candidate);
        if (clash.getName() != null && normalizeName(clash.getName()).equals(normalizeName(name))) {
            return candidate;
        }
        for (int suffix = 2; suffix < 100; suffix++) {
            String next = candidate + "-" + suffix;
            if (!byCode.containsKey(next)) {
                return next;
            }
        }
        throw new IllegalStateException("Could not create a unique code for " + name);
    }

    private static String validUrl(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            URI uri = URI.create(value.trim());
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                return null;
            }
            return uri.toString();
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String normalizeName(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }

    private static int sum(Map<String, Object> summary, String key) {
        Object value = summary.get(key);
        return value instanceof Integer number ? number : 0;
    }
}
