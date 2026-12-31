package com.futurepath.service;

import com.futurepath.config.OfficialAdmissionsSources;
import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class OfficialAdmissionsCatalogSyncService {
    private static final int MAX_RESPONSE_BYTES = 2_000_000;
    private static final Pattern APS_VALUE = Pattern.compile(
            "^(?:minimum\\s*)?(?:aps\\s*)?[:=\\-]?\\s*(\\d{1,2})\\s*$",
            Pattern.CASE_INSENSITIVE);
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository courseRepository;

    @Scheduled(initialDelay = 20_000, fixedDelay = 86_400_000)
    public void syncOfficialSources() {
        for (OfficialAdmissionsSources.Source source : OfficialAdmissionsSources.firstCohort()) {
            institutionRepository.findByCode(source.institutionCode())
                    .ifPresent(institution -> syncSource(institution, source));
        }
    }

    private void syncSource(Institution institution, OfficialAdmissionsSources.Source source) {
        try {
            HtmlPage admissionsPage = fetchHtml(source.uri(), source.allowedDomain());
            if (admissionsPage.errorStatus() != null) {
                updateStatus(institution, admissionsPage.errorStatus(), admissionsPage.errorMessage());
                return;
            }

            URI catalogSource = admissionsPage.uri();
            List<CourseRow> rows = parseCourseRows(admissionsPage.html(), catalogSource);
            if (rows.isEmpty() && source.courseListingUri() != null) {
                HtmlPage courseListingPage = fetchHtml(source.courseListingUri(), source.allowedDomain());
                if (courseListingPage.errorStatus() != null) {
                    updateStatus(institution, courseListingPage.errorStatus(), courseListingPage.errorMessage());
                    return;
                }
                catalogSource = courseListingPage.uri();
                rows = parseBrowseableCourseLinks(courseListingPage.html(), catalogSource, source.allowedDomain());
            }

            int imported = upsertBrowseableCourses(institution, rows, catalogSource);
            if (imported == 0) {
                updateStatus(institution, "NO_STRUCTURED_REQUIREMENTS",
                        "The official pages were reachable, but no course listings or requirements were extractable.");
            } else if (institution.isApsRulesVerified()) {
                long verifiedCourses = courseRepository.findByInstitutionIdOrderByNameAsc(institution.getId())
                        .stream()
                        .filter(InstitutionCourse::isRequirementsVerified)
                        .count();
                if (verifiedCourses > 0) {
                    updateStatus(institution, "PARTIALLY_VERIFIED",
                            "Official APS rules and " + verifiedCourses
                                    + " course requirement(s) are verified; other listings remain browse-only.");
                    return;
                }
                updateStatus(institution, "PARSED_BROWSE_ONLY",
                        "Imported " + imported + " course listing(s); no course requirements are verified yet.");
            } else {
                updateStatus(institution, "PARSED_BROWSE_ONLY",
                        "Imported " + imported + " course listing(s); APS eligibility remains disabled until scoring and full course requirements are verified.");
            }
        } catch (IOException exception) {
            log.warn("Could not retrieve official admissions source for {}: {}", institution.getCode(), exception.getMessage());
            updateStatus(institution, "FETCH_FAILED", "The official source could not be retrieved.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Admissions source sync was interrupted for {}", institution.getCode());
            updateStatus(institution, "INTERRUPTED", "The source check was interrupted before completion.");
        }
    }

    private HtmlPage fetchHtml(URI uri, String allowedDomain) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(12))
                .header("User-Agent", "FuturePathAdmissionsCatalog/1.0")
                .header("Accept", "text/html")
                .GET()
                .build();
        HttpResponse<InputStream> response = HTTP_CLIENT.send(
                request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (!isAllowedHost(response.uri(), allowedDomain)) {
                return HtmlPage.failure(response.uri(), "SOURCE_HOST_REJECTED",
                        "The source redirected outside its official institution domain.");
            }
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                return HtmlPage.failure(response.uri(), "ACCESS_DENIED",
                        "The official source denied automated access; no access restrictions were bypassed.");
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return HtmlPage.failure(response.uri(), "HTTP_ERROR",
                        "The official source returned HTTP " + response.statusCode() + ".");
            }
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            if (!contentType.toLowerCase(Locale.ROOT).contains("text/html")) {
                return HtmlPage.failure(response.uri(), "UNSUPPORTED_FORMAT",
                        "The official source is not an HTML page; document extraction is not yet supported.");
            }
            byte[] bytes = body.readNBytes(MAX_RESPONSE_BYTES + 1);
            if (bytes.length > MAX_RESPONSE_BYTES) {
                return HtmlPage.failure(response.uri(), "RESPONSE_TOO_LARGE",
                        "The official page exceeded the 2 MB import limit.");
            }
            return new HtmlPage(response.uri(),
                    new String(bytes, java.nio.charset.StandardCharsets.UTF_8), null, null);
        }
    }

    static List<CourseRow> parseCourseRows(String html, URI source) {
        Document document = Jsoup.parse(html, source.toString());
        List<CourseRow> rows = new ArrayList<>();
        for (Element table : document.select("table")) {
            Element headerRow = table.select("thead tr").first();
            if (headerRow == null) {
                headerRow = table.select("tr").first();
            }
            if (headerRow == null) {
                continue;
            }

            Elements headers = headerRow.select("th, td");
            int courseColumn = findColumn(headers, List.of("course", "programme", "program", "qualification", "degree"));
            if (courseColumn < 0) {
                continue;
            }
            int apsColumn = findColumn(headers, List.of("minimum aps", "aps", "admission point score", "admission points"));
            int openingColumn = findColumn(headers, List.of("opening date", "applications open", "opens"));
            int closingColumn = findColumn(headers, List.of("closing date", "applications close", "closes", "deadline"));
            Elements tableRows = table.select("tr");
            for (Element row : tableRows) {
                if (row == headerRow) {
                    continue;
                }
                Elements cells = row.select("td, th");
                if (courseColumn >= cells.size()) {
                    continue;
                }
                String name = normalize(cells.get(courseColumn).text());
                if (name.isBlank() || name.length() > 200) {
                    continue;
                }
                Integer minimumAps = apsColumn >= 0 && apsColumn < cells.size()
                        ? parseMinimumAps(cells.get(apsColumn).text())
                        : null;
                java.time.LocalDate openingDate = openingColumn >= 0 && openingColumn < cells.size()
                        ? ApplicationDateDiscoveryService.parseDateCell(cells.get(openingColumn).text())
                        : null;
                java.time.LocalDate closingDate = closingColumn >= 0 && closingColumn < cells.size()
                        ? ApplicationDateDiscoveryService.parseDateCell(cells.get(closingColumn).text())
                        : null;
                rows.add(new CourseRow(name, minimumAps, source, openingDate, closingDate));
            }
        }
        return rows.stream().distinct().toList();
    }

    static List<CourseRow> parseBrowseableCourseLinks(String html, URI source, String allowedDomain) {
        Document document = Jsoup.parse(html, source.toString());
        Map<String, CourseRow> rowsByName = new LinkedHashMap<>();
        for (Element link : document.select("a[href*=/course-finder/undergraduate/]")) {
            String name = normalize(link.text()).replaceAll("[,;:]+$", "").trim();
            URI courseUri = URI.create(link.absUrl("href"));
            if (name.isBlank() || name.length() > 200 || !isAllowedHost(courseUri, allowedDomain)) {
                continue;
            }

            Element listItem = link.closest("li");
            String listItemContext = listItem == null ? "" : normalize(listItem.ownText());
            if (listItemContext.contains("Bachelor of Commerce") && !name.contains("Bachelor of Commerce")) {
                name = "Bachelor of Commerce (" + name + ")";
            } else if (listItemContext.startsWith("Engineering, in a range of fields")
                    && !name.contains("Engineering")) {
                name = "Engineering - " + name;
            } else if (listItemContext.startsWith("Bachelor of Health Sciences")
                    && !name.contains("Bachelor of Health Sciences")) {
                name = "Bachelor of Health Sciences - " + name;
            }
            rowsByName.putIfAbsent(name.toLowerCase(Locale.ROOT),
                    new CourseRow(name, null, courseUri, null, null));
        }
        return List.copyOf(rowsByName.values());
    }

    private static int findColumn(Elements headers, List<String> candidates) {
        for (int index = 0; index < headers.size(); index++) {
            String header = normalize(headers.get(index).text()).toLowerCase(Locale.ROOT);
            if (candidates.stream().anyMatch(header::contains)) {
                return index;
            }
        }
        return -1;
    }

    private static Integer parseMinimumAps(String value) {
        Matcher matcher = APS_VALUE.matcher(normalize(value));
        if (!matcher.matches()) {
            return null;
        }
        return Integer.valueOf(matcher.group(1));
    }

    private int upsertBrowseableCourses(Institution institution, List<CourseRow> rows, URI source) {
        if (rows.isEmpty()) {
            return 0;
        }
        List<InstitutionCourse> existingCourses = courseRepository
                .findByInstitutionIdOrderByNameAsc(institution.getId());
        Map<String, InstitutionCourse> coursesByNormalizedName = new HashMap<>();
        existingCourses.forEach(course -> coursesByNormalizedName.put(
                course.getName().toLowerCase(Locale.ROOT), course));
        int imported = 0;
        for (CourseRow row : rows) {
            String normalizedName = row.name().toLowerCase(Locale.ROOT);
            InstitutionCourse course = coursesByNormalizedName.get(normalizedName);
            if (course == null) {
                course = new InstitutionCourse();
                course.setInstitution(institution);
                course.setName(row.name());
                course.setRequirementsVerified(false);
                coursesByNormalizedName.put(normalizedName, course);
            }
            if (!course.isRequirementsVerified() && row.minimumAps() != null) {
                course.setMinimumAps(row.minimumAps());
            }
            URI courseSource = row.sourceUri() == null ? source : row.sourceUri();
            course.setOfficialSourceUrl(courseSource.toString());
            course.setRequirementsSourceCheckedAt(Instant.now());
            if ((row.openingDate() != null || row.closingDate() != null)
                    && (row.closingDate() == null || row.openingDate() == null
                            || !row.closingDate().isBefore(row.openingDate()))) {
                course.setApplicationOpeningDate(row.openingDate());
                course.setApplicationClosingDate(row.closingDate());
                course.setApplicationDatesVerified(true);
                course.setApplicationDatesSourceUrl(courseSource.toString());
                course.setApplicationDatesVerifiedAt(Instant.now());
            }
            courseRepository.save(course);
            imported++;
        }
        return imported;
    }

    private void updateStatus(Institution institution, String status, String message) {
        institution.setAdmissionsSourceCheckedAt(Instant.now());
        institution.setAdmissionsSourceStatus(status);
        institution.setAdmissionsSourceMessage(message);
        institutionRepository.save(institution);
    }

    private static boolean isAllowedHost(URI uri, String allowedDomain) {
        String host = uri.getHost();
        return "https".equalsIgnoreCase(uri.getScheme())
                && host != null
                && (host.equalsIgnoreCase(allowedDomain)
                || host.toLowerCase(Locale.ROOT).endsWith("." + allowedDomain));
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }

    private record HtmlPage(URI uri, String html, String errorStatus, String errorMessage) {
        private static HtmlPage failure(URI uri, String status, String message) {
            return new HtmlPage(uri, null, status, message);
        }
    }

    record CourseRow(String name, Integer minimumAps, URI sourceUri,
                     java.time.LocalDate openingDate, java.time.LocalDate closingDate) {
        CourseRow(String name, Integer minimumAps, URI sourceUri) {
            this(name, minimumAps, sourceUri, null, null);
        }
    }
}
