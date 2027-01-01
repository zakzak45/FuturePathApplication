package com.futurepath.service;

import com.futurepath.config.OfficialAdmissionsSources;
import com.futurepath.entity.ApplicationDateSource;
import com.futurepath.entity.ApplicationVerificationLog;
import com.futurepath.entity.Institution;
import com.futurepath.repository.ApplicationDateSourceRepository;
import com.futurepath.repository.ApplicationVerificationLogRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Discovers and monitors university application dates from official institutional
 * sources on a schedule. It only applies dates that are explicitly stated on an
 * official page. Uncertain or incomplete results never overwrite reliable data.
 *
 * Safeguards: https only, official domain only, robots.txt respected, request
 * timeouts, one request at a time with a minimum gap, response size cap, and no
 * invented or estimated dates.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ApplicationDateDiscoveryService {

    static final ZoneId SOUTH_AFRICA = ZoneId.of("Africa/Johannesburg");
    private static final int MAX_RESPONSE_BYTES = 2_000_000;
    private static final int MAX_REDIRECT_HOPS = 3;

    private static final Pattern TEXT_DATE = Pattern.compile(
            "\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+"
                    + "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|"
                    + "aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
                    + "\\.?,?\\s+(\\d{4})\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ISO_DATE = Pattern.compile("\\b(20\\d{2})-(\\d{2})-(\\d{2})\\b");
    private static final Pattern CLOSING_KEYWORD = Pattern.compile(
            "clos(?:ing|es|e)\\s*(?:date|on|at)?|deadline|last\\s+date", Pattern.CASE_INSENSITIVE);
    private static final Pattern OPENING_KEYWORD = Pattern.compile(
            "open(?:ing|s)?\\s*(?:date|on|at|from)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern ACADEMIC_YEAR = Pattern.compile(
            "\\b(20\\d{2})\\s*(?:academic\\s+year|academic|intake|admissions?)",
            Pattern.CASE_INSENSITIVE);

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private final InstitutionRepository institutionRepository;
    private final ApplicationDateSourceRepository historyRepository;
    private final ApplicationVerificationLogRepository verificationLogRepository;
    private final ApplicationCycleService cycleService;

    @Value("${app.admissions.discovery.enabled:true}")
    private boolean discoveryEnabled;

    @Value("${app.admissions.discovery.min-request-gap-ms:1000}")
    private long minRequestGapMs;

    private final Map<String, RobotsRules> robotsCache = new HashMap<>();
    private final Object throttleLock = new Object();
    private long lastRequestAt = 0L;

    @Scheduled(
            initialDelayString = "${app.admissions.discovery.initial-delay-ms:60000}",
            fixedDelayString = "${app.admissions.discovery.interval-ms:86400000}")
    public void scheduledDiscovery() {
        if (!discoveryEnabled) {
            return;
        }
        discoverNow();
    }

    /**
     * Runs one discovery pass. Safe to call from the scheduler or an admin action.
     */
    public DiscoverySummary discoverNow() {
        return discoverNow(null);
    }

    /**
     * Runs discovery for one explicitly requested academic year. Year-specific
     * checks only apply results when the official page identifies that year.
     */
    public DiscoverySummary discoverNow(Integer targetAcademicYear) {
        if (targetAcademicYear != null && (targetAcademicYear < 2020 || targetAcademicYear > 2100)) {
            throw new IllegalArgumentException("Academic year must be between 2020 and 2100");
        }
        int checked = 0;
        int updated = 0;
        int failed = 0;
        int unverified = 0;
        List<Institution> universities = institutionRepository.findAll();
        String runId = java.util.UUID.randomUUID().toString();
        for (Institution institution : universities) {
            Optional<URI> source = sourceUriFor(institution);
            if (source.isEmpty()) {
                continue;
            }
            checked++;
            Instant startedAt = Instant.now();
            DiscoveryOutcome outcome = discoverForInstitution(institution, source.get(), targetAcademicYear);
            recordVerificationLog(runId, institution, source.get(), outcome, startedAt);
            switch (outcome) {
                case UPDATED -> updated++;
                case UNVERIFIED -> unverified++;
                case FAILED -> failed++;
                default -> { }
            }
        }
        log.info("Application date discovery finished: checked={} updated={} unverified={} failed={}",
                checked, updated, unverified, failed);
        return new DiscoverySummary(checked, updated, unverified, failed);
    }

    private Optional<URI> sourceUriFor(Institution institution) {
        String candidate = firstHttps(institution.getApplicationUrl(), institution.getOfficialAdmissionsUrl());
        if (candidate == null) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(candidate);
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    ? Optional.of(uri) : Optional.empty();
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private String firstHttps(String... values) {
        for (String value : values) {
            if (value != null && value.trim().toLowerCase(Locale.ROOT).startsWith("https://")) {
                return value.trim();
            }
        }
        return null;
    }

    private DiscoveryOutcome discoverForInstitution(Institution institution, URI sourceUri,
                                                     Integer targetAcademicYear) {
        String allowedDomain = allowedDomainFor(institution, sourceUri);
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(SOUTH_AFRICA);
        try {
            if (!isAllowedByRobots(sourceUri)) {
                recordHistory(institution, sourceUri, "FAILED", null, null, null, null,
                        "robots.txt disallows automated access to this page; it was not fetched.", false, now);
                return DiscoveryOutcome.FAILED;
            }
            PageResult page = fetchHtml(sourceUri, allowedDomain);
            if (page.errorStatus != null) {
                recordHistory(institution, page.finalUri != null ? page.finalUri : sourceUri,
                        "FAILED", null, null, null, null, page.message, false, now);
                return DiscoveryOutcome.FAILED;
            }

            DiscoveredDates discovered = parseApplicationDates(page.html, today, targetAcademicYear);
            if (!discovered.reliable()) {
                recordHistory(institution, page.finalUri, "UNVERIFIED",
                        discovered.openingDate(), discovered.closingDate(), discovered.academicYear(), null,
                        discovered.message(), false, now);
                return DiscoveryOutcome.UNVERIFIED;
            }
            if (targetAcademicYear != null
                    && !Objects.equals(discovered.academicYear(), targetAcademicYear)) {
                recordHistory(institution, page.finalUri, "UNVERIFIED",
                        discovered.openingDate(), discovered.closingDate(), discovered.academicYear(), null,
                        "The official page did not clearly identify the requested academic year; existing data was kept.",
                        false, now);
                return DiscoveryOutcome.UNVERIFIED;
            }

            LocalDate opening = discovered.openingDate() != null ? discovered.openingDate()
                    : targetAcademicYear == null ? institution.getApplicationOpeningDate() : null;
            LocalDate closing = discovered.closingDate();
            if (opening != null && closing != null && closing.isBefore(opening)) {
                recordHistory(institution, page.finalUri, "UNVERIFIED",
                        opening, closing, discovered.academicYear(), null,
                        "The discovered opening and closing dates conflict; existing data was kept.", false, now);
                return DiscoveryOutcome.UNVERIFIED;
            }

            Integer academicYear = discovered.academicYear() != null
                    ? discovered.academicYear() : institution.getAcademicYear();
            String applicationUrl = institution.getApplicationUrl();
            if (applicationUrl == null || applicationUrl.isBlank()) {
                Optional<String> discoveredUrl = findOfficialApplicationLink(page.html, page.finalUri, allowedDomain);
                if (discoveredUrl.isPresent()) {
                    applicationUrl = discoveredUrl.get();
                }
            }

            boolean changed = !Objects.equals(institution.getApplicationOpeningDate(), opening)
                    || !Objects.equals(institution.getApplicationClosingDate(), closing)
                    || !institution.isApplicationDatesVerified()
                    || !Objects.equals(institution.getAcademicYear(), academicYear)
                    || !Objects.equals(institution.getApplicationUrl(), applicationUrl);

            if (targetAcademicYear == null) {
                institution.setApplicationOpeningDate(opening);
                institution.setApplicationClosingDate(closing);
                institution.setAcademicYear(academicYear);
                institution.setApplicationUrl(applicationUrl);
                institution.setApplicationDatesVerified(true);
                institution.setApplicationDatesSourceUrl(page.finalUri.toString());
                institution.setApplicationDatesVerifiedAt(now);
                institution.setApplicationDatesUpdatedAt(now);
                institutionRepository.save(institution);
            } else {
                boolean cycleChanged;
                try {
                    cycleChanged = cycleService.syncOfficialCycle(
                            institution, targetAcademicYear, opening, closing, page.finalUri.toString(), applicationUrl);
                } catch (IllegalArgumentException exception) {
                    recordHistory(institution, page.finalUri, "UNVERIFIED",
                            opening, closing, targetAcademicYear, null,
                            "The discovered closing date conflicts with existing cycle data; existing data was kept.",
                            false, now);
                    return DiscoveryOutcome.UNVERIFIED;
                }
                changed = changed || cycleChanged;
            }

            String message = changed
                    ? "Application dates were updated from the official source."
                    : "The official source confirms the existing application dates.";
            recordHistory(institution, page.finalUri, "VERIFIED", opening, closing, academicYear, null,
                    message, changed, now);
            return changed ? DiscoveryOutcome.UPDATED : DiscoveryOutcome.CONFIRMED;
        } catch (IOException exception) {
            log.warn("Could not retrieve official application page for {}: {}",
                    institution.getCode(), exception.getMessage());
            recordHistory(institution, sourceUri, "FAILED", null, null, null, null,
                    "The official source could not be retrieved.", false, now);
            return DiscoveryOutcome.FAILED;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            recordHistory(institution, sourceUri, "FAILED", null, null, null, null,
                    "The source check was interrupted before completion.", false, now);
            return DiscoveryOutcome.FAILED;
        }
    }

    private void recordVerificationLog(String runId, Institution institution, URI sourceUri,
                                       DiscoveryOutcome outcome, Instant startedAt) {
        try {
            ApplicationVerificationLog logRow = new ApplicationVerificationLog();
            logRow.setRunId(runId);
            logRow.setInstitutionId(institution.getId());
            logRow.setSourceUrl(sourceUri == null ? null : sourceUri.toString());
            logRow.setOutcome(outcome.name());
            logRow.setMessage(switch (outcome) {
                case UPDATED -> "Application dates were updated from the official source.";
                case CONFIRMED -> "The official source confirms the existing application dates.";
                case UNVERIFIED -> "No reliable dates were found or the result was ambiguous. Existing data was kept and flagged for admin review.";
                case FAILED -> "The official source could not be checked. Verified data was not changed.";
            });
            logRow.setStartedAt(startedAt);
            logRow.setFinishedAt(Instant.now());
            verificationLogRepository.save(logRow);
        } catch (RuntimeException exception) {
            log.warn("Could not write verification log for {}: {}", institution.getCode(), exception.getMessage());
        }
    }

    private void recordHistory(Institution institution, URI sourceUri, String status,
                               LocalDate opening, LocalDate closing, Integer academicYear,
                               java.time.LocalTime closingTime, String message, boolean applied, Instant now) {
        ApplicationDateSource history = new ApplicationDateSource();
        history.setInstitutionId(institution.getId());
        history.setSourceUrl(sourceUri == null ? "unknown" : sourceUri.toString());
        history.setSourceType("AUTOMATED_DISCOVERY");
        history.setDiscoveryStatus(status);
        history.setAcademicYear(academicYear);
        history.setOpeningDate(opening);
        history.setClosingDate(closing);
        history.setClosingTime(closingTime);
        history.setMessage(truncate(message, 1000));
        history.setApplied(applied);
        history.setCheckedAt(now);
        historyRepository.save(history);
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max - 1) + "…";
    }

    // ---------------------------------------------------------------- fetching

    private PageResult fetchHtml(URI requested, String allowedDomain) throws IOException, InterruptedException {
        URI current = requested;
        for (int hop = 0; hop <= MAX_REDIRECT_HOPS; hop++) {
            if (!isOfficialHost(current, allowedDomain)) {
                return PageResult.failure(current, "SOURCE_HOST_REJECTED",
                        "The source is outside the official institution domain.");
            }
            throttle();
            HttpRequest request = HttpRequest.newBuilder(current)
                    .timeout(Duration.ofSeconds(15))
                    .header("User-Agent", "FuturePathAdmissionsDiscovery/1.0")
                    .header("Accept", "text/html")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = HTTP_CLIENT.send(
                    request, HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                try (InputStream ignored = response.body()) {
                    String location = response.headers().firstValue("Location").orElse(null);
                    if (location == null || location.isBlank()) {
                        return PageResult.failure(current, "HTTP_ERROR",
                                "The official source redirected without a location.");
                    }
                    current = current.resolve(location);
                    continue;
                }
            }
            try (InputStream body = response.body()) {
                if (status == 401 || status == 403) {
                    return PageResult.failure(current, "ACCESS_DENIED",
                            "The official source denied automated access; no access restrictions were bypassed.");
                }
                if (status < 200 || status >= 300) {
                    return PageResult.failure(current, "HTTP_ERROR",
                            "The official source returned HTTP " + status + ".");
                }
                String contentType = response.headers().firstValue("Content-Type").orElse("");
                if (!contentType.toLowerCase(Locale.ROOT).contains("text/html")) {
                    return PageResult.failure(current, "UNSUPPORTED_FORMAT",
                            "The official source is not an HTML page.");
                }
                byte[] bytes = body.readNBytes(MAX_RESPONSE_BYTES + 1);
                if (bytes.length > MAX_RESPONSE_BYTES) {
                    return PageResult.failure(current, "RESPONSE_TOO_LARGE",
                            "The official page exceeded the 2 MB import limit.");
                }
                return new PageResult(current, new String(bytes, StandardCharsets.UTF_8), null, null);
            }
        }
        return PageResult.failure(current, "TOO_MANY_REDIRECTS",
                "The official source redirected too many times.");
    }

    private void throttle() {
        synchronized (throttleLock) {
            long now = System.currentTimeMillis();
            long wait = minRequestGapMs - (now - lastRequestAt);
            if (wait > 0) {
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            lastRequestAt = System.currentTimeMillis();
        }
    }

    private boolean isAllowedByRobots(URI uri) {
        String origin = uri.getScheme() + "://" + uri.getHost();
        RobotsRules rules;
        synchronized (robotsCache) {
            rules = robotsCache.get(origin);
        }
        if (rules == null) {
            rules = fetchRobots(uri, origin);
            synchronized (robotsCache) {
                robotsCache.put(origin, rules);
            }
        }
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        return rules.allows(path);
    }

    private RobotsRules fetchRobots(URI target, String origin) {
        URI robotsUri = URI.create(origin + "/robots.txt");
        try {
            throttle();
            HttpRequest request = HttpRequest.newBuilder(robotsUri)
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "FuturePathAdmissionsDiscovery/1.0")
                    .GET()
                    .build();
            HttpResponse<InputStream> response = HTTP_CLIENT.send(
                    request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                int status = response.statusCode();
                if (status == 401 || status == 403) {
                    return RobotsRules.disallowAll();
                }
                if (status < 200 || status >= 300) {
                    return RobotsRules.allowAll();
                }
                byte[] bytes = body.readNBytes(100_000);
                return RobotsRules.parse(new String(bytes, StandardCharsets.UTF_8));
            }
        } catch (IOException | InterruptedException | IllegalArgumentException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            // No usable robots.txt: treat as allowed, but all other safeguards still apply.
            return RobotsRules.allowAll();
        }
    }

    private String allowedDomainFor(Institution institution, URI sourceUri) {
        for (OfficialAdmissionsSources.Source source : OfficialAdmissionsSources.all()) {
            if (source.institutionCode().equalsIgnoreCase(institution.getCode())) {
                return source.allowedDomain();
            }
        }
        return rootDomain(sourceUri.getHost());
    }

    private static String rootDomain(String host) {
        if (host == null) {
            return "";
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("www.")) {
            normalized = normalized.substring(4);
        }
        String[] parts = normalized.split("\\.");
        if (parts.length <= 2) {
            return normalized;
        }
        String lastTwo = parts[parts.length - 2] + "." + parts[parts.length - 1];
        if (lastTwo.equals("ac.za") || lastTwo.equals("co.za") || lastTwo.equals("org.za")) {
            return parts.length >= 3
                    ? parts[parts.length - 3] + "." + lastTwo
                    : normalized;
        }
        return lastTwo;
    }

    private static boolean isOfficialHost(URI uri, String allowedDomain) {
        String host = uri.getHost();
        if (host == null || allowedDomain == null || allowedDomain.isBlank()) {
            return false;
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        String lowerDomain = allowedDomain.toLowerCase(Locale.ROOT);
        return "https".equalsIgnoreCase(uri.getScheme())
                && (lowerHost.equals(lowerDomain) || lowerHost.endsWith("." + lowerDomain));
    }

    // ---------------------------------------------------------------- parsing

    static DiscoveredDates parseApplicationDates(String html, LocalDate today) {
        return parseApplicationDates(html, today, null);
    }

    static DiscoveredDates parseApplicationDates(String html, LocalDate today, Integer targetAcademicYear) {
        Document document = Jsoup.parse(html == null ? "" : html);
        document.select("script, style, noscript").remove();
        String text = document.text().replaceAll("\\s+", " ");

        TreeSet<LocalDate> openingDates = new TreeSet<>();
        TreeSet<LocalDate> closingDates = new TreeSet<>();

        List<DateMention> mentions = new ArrayList<>();
        Matcher textMatcher = TEXT_DATE.matcher(text);
        while (textMatcher.find()) {
            LocalDate date = parseTextDate(textMatcher.group(1), textMatcher.group(2), textMatcher.group(3));
            if (date != null) {
                mentions.add(new DateMention(textMatcher.start(), date));
            }
        }
        Matcher isoMatcher = ISO_DATE.matcher(text);
        while (isoMatcher.find()) {
            try {
                LocalDate date = LocalDate.parse(isoMatcher.group(0), DateTimeFormatter.ISO_LOCAL_DATE);
                mentions.add(new DateMention(isoMatcher.start(), date));
            } catch (DateTimeParseException ignored) {
                // Ignore invalid ISO-looking text.
            }
        }

        for (DateMention mention : mentions) {
            int minYear = today.getYear() - 1;
            int maxYear = today.getYear() + 3;
            if (mention.date().getYear() < minYear || mention.date().getYear() > maxYear) {
                continue;
            }
            int sentenceStart = sentenceStart(text, mention.start());
            int sentenceEnd = sentenceEnd(text, mention.start());
            int windowStart = Math.max(sentenceStart, mention.start() - 80);
            int windowEnd = Math.min(sentenceEnd, mention.start() + 40);
            String window = text.substring(windowStart, windowEnd).toLowerCase(Locale.ROOT);
            int dateOffset = mention.start() - windowStart;

            int closingDistance = nearestKeywordDistance(CLOSING_KEYWORD, window, dateOffset);
            int openingDistance = nearestKeywordDistance(OPENING_KEYWORD, window, dateOffset);
            if (closingDistance < 0 && openingDistance < 0) {
                continue;
            }
            if (closingDistance >= 0 && (openingDistance < 0 || closingDistance <= openingDistance)) {
                closingDates.add(mention.date());
            } else {
                openingDates.add(mention.date());
            }
        }

        if (closingDates.size() > 1 || openingDates.size() > 1) {
            return DiscoveredDates.unverified(
                    "Multiple conflicting application dates were found; existing data was kept.");
        }
        if (closingDates.isEmpty()) {
            return DiscoveredDates.unverified(
                    "No reliable closing date was stated on the official page; existing data was kept.");
        }
        LocalDate opening = openingDates.isEmpty() ? null : openingDates.first();
        LocalDate closing = closingDates.first();
        if (opening != null && closing.isBefore(opening)) {
            return DiscoveredDates.unverified(
                    "The discovered opening and closing dates conflict; existing data was kept.");
        }
        Integer explicitYear = extractAcademicYear(text);
        if (targetAcademicYear != null && !Objects.equals(explicitYear, targetAcademicYear)) {
            return DiscoveredDates.unverified(
                    "The official page does not clearly identify the requested academic year; existing data was kept.");
        }
        Integer academicYear = explicitYear != null ? explicitYear
                : targetAcademicYear == null ? closing.getYear() : null;
        return new DiscoveredDates(opening, closing, academicYear, true,
                "Application dates were found on the official page.");
    }

    private static int sentenceStart(String text, int position) {
        int start = 0;
        for (int index = position - 1; index >= 0; index--) {
            char character = text.charAt(index);
            if (character == '.' || character == '?' || character == '!' || character == '\n') {
                if (index + 1 < position && Character.isWhitespace(text.charAt(index + 1))) {
                    start = index + 2;
                    break;
                }
            }
        }
        return start;
    }

    private static int sentenceEnd(String text, int position) {
        for (int index = position; index < text.length(); index++) {
            char character = text.charAt(index);
            if (character == '.' || character == '?' || character == '!') {
                return index;
            }
        }
        return text.length();
    }

    static LocalDate parseDateCell(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        Matcher textMatcher = TEXT_DATE.matcher(value);
        if (textMatcher.find()) {
            return parseTextDate(textMatcher.group(1), textMatcher.group(2), textMatcher.group(3));
        }
        Matcher isoMatcher = ISO_DATE.matcher(value);
        if (isoMatcher.find()) {
            try {
                return LocalDate.parse(isoMatcher.group(0), DateTimeFormatter.ISO_LOCAL_DATE);
            } catch (DateTimeParseException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Integer extractAcademicYear(String text) {
        Matcher matcher = ACADEMIC_YEAR.matcher(text);
        List<Integer> years = new ArrayList<>();
        while (matcher.find()) {
            int year = Integer.parseInt(matcher.group(1));
            if (year >= 2020 && year <= 2100) {
                years.add(year);
            }
        }
        if (years.isEmpty()) {
            return null;
        }
        int first = years.get(0);
        return years.stream().allMatch(year -> year == first) ? first : null;
    }

    public static LocalDate parseTextDate(String dayText, String monthText, String yearText) {
        try {
            int day = Integer.parseInt(dayText);
            int year = Integer.parseInt(yearText);
            String monthKey = monthText.toLowerCase(Locale.ROOT);
            String[] months = {"jan", "feb", "mar", "apr", "may", "jun",
                    "jul", "aug", "sep", "oct", "nov", "dec"};
            int month = -1;
            for (int index = 0; index < months.length; index++) {
                if (monthKey.startsWith(months[index])) {
                    month = index + 1;
                    break;
                }
            }
            if (month < 1) {
                return null;
            }
            return LocalDate.of(year, month, day);
        } catch (NumberFormatException | java.time.DateTimeException exception) {
            return null;
        }
    }

    private static int nearestKeywordDistance(Pattern keywordPattern, String window, int dateOffset) {
        Matcher matcher = keywordPattern.matcher(window);
        int best = -1;
        while (matcher.find()) {
            int keywordStart = matcher.start();
            int keywordEnd = matcher.end();
            int distance = dateOffset < keywordStart
                    ? keywordStart - dateOffset
                    : (dateOffset > keywordEnd ? dateOffset - keywordEnd : 0);
            if (distance <= 60 && (best < 0 || distance < best)) {
                best = distance;
            }
        }
        return best;
    }

    private Optional<String> findOfficialApplicationLink(String html, URI pageUri, String allowedDomain) {
        Document document = Jsoup.parse(html == null ? "" : html, pageUri.toString());
        for (Element link : document.select("a[href]")) {
            String href = link.absUrl("href");
            String text = (link.text() + " " + href).toLowerCase(Locale.ROOT);
            if (!text.contains("apply") && !text.contains("application")) {
                continue;
            }
            try {
                URI candidate = URI.create(href);
                if (isOfficialHost(candidate, allowedDomain) && candidate.getHost() != null) {
                    return Optional.of(candidate.toString());
                }
            } catch (IllegalArgumentException ignored) {
                // Skip invalid links.
            }
        }
        return Optional.empty();
    }

    public enum DiscoveryOutcome {
        UPDATED, CONFIRMED, UNVERIFIED, FAILED
    }

    public record DiscoverySummary(int checked, int updated, int unverified, int failed) {
    }

    private record PageResult(URI finalUri, String html, String errorStatus, String message) {
        private static PageResult failure(URI uri, String status, String message) {
            return new PageResult(uri, null, status, message);
        }
    }

    private record DateMention(int start, LocalDate date) {
    }

    record DiscoveredDates(LocalDate openingDate, LocalDate closingDate, Integer academicYear,
                           boolean reliable, String message) {
        private static DiscoveredDates unverified(String message) {
            return new DiscoveredDates(null, null, null, false, message);
        }
    }

    static final class RobotsRules {
        private final List<String> disallow;
        private final List<String> allow;
        private final boolean denyAll;

        private RobotsRules(List<String> disallow, List<String> allow, boolean denyAll) {
            this.disallow = disallow;
            this.allow = allow;
            this.denyAll = denyAll;
        }

        static RobotsRules allowAll() {
            return new RobotsRules(List.of(), List.of(), false);
        }

        static RobotsRules disallowAll() {
            return new RobotsRules(List.of(), List.of(), true);
        }

        static RobotsRules parse(String content) {
            List<String> disallowRules = new ArrayList<>();
            List<String> allowRules = new ArrayList<>();
            boolean appliesToUs = false;
            boolean sawUserAgent = false;
            for (String rawLine : content.split("\\r?\\n")) {
                String line = rawLine.trim();
                int comment = line.indexOf('#');
                if (comment >= 0) {
                    line = line.substring(0, comment).trim();
                }
                if (line.isEmpty()) {
                    continue;
                }
                int colon = line.indexOf(':');
                if (colon < 0) {
                    continue;
                }
                String key = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                String value = line.substring(colon + 1).trim();
                if ("user-agent".equals(key)) {
                    appliesToUs = "*".equals(value) || value.toLowerCase(Locale.ROOT).contains("futurepath");
                    sawUserAgent = true;
                } else if (appliesToUs && ("disallow".equals(key) || "allow".equals(key)) && !value.isEmpty()) {
                    String path = value.replace("$", "").replace("*", "");
                    if ("disallow".equals(key)) {
                        disallowRules.add(path);
                    } else {
                        allowRules.add(path);
                    }
                } else if (!sawUserAgent) {
                    // Rules before any user-agent line are ignored.
                }
            }
            return new RobotsRules(disallowRules, allowRules, false);
        }

        boolean allows(String path) {
            if (denyAll) {
                return false;
            }
            int longestDisallow = longestMatch(disallow, path);
            int longestAllow = longestMatch(allow, path);
            return longestDisallow < 0 || longestAllow >= longestDisallow;
        }

        private static int longestMatch(List<String> rules, String path) {
            int longest = -1;
            for (String rule : rules) {
                if (rule != null && !rule.isEmpty() && path.startsWith(rule)) {
                    longest = Math.max(longest, rule.length());
                }
            }
            return longest;
        }
    }
}
