package com.futurepath.service;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OfficialAdmissionsCatalogSyncServiceTest {

    @Test
    void parsesCourseRowsAndOnlyAcceptsUnambiguousMinimumApsValues() {
        String html = """
                <table>
                  <thead><tr><th>Programme</th><th>Minimum APS</th></tr></thead>
                  <tbody>
                    <tr><td>Bachelor of Science</td><td>32</td></tr>
                    <tr><td>Diploma in Design</td><td>Minimum APS: 24</td></tr>
                    <tr><td>Bachelor of Arts</td><td>24-30</td></tr>
                  </tbody>
                </table>
                <table>
                  <tr><th>Mark band</th><th>APS</th></tr>
                  <tr><td>80-89%</td><td>7</td></tr>
                </table>
                """;

        List<OfficialAdmissionsCatalogSyncService.CourseRow> rows =
                OfficialAdmissionsCatalogSyncService.parseCourseRows(
                        html, URI.create("https://example.ac.za/admissions"));

        URI source = URI.create("https://example.ac.za/admissions");
        assertEquals(List.of(
                new OfficialAdmissionsCatalogSyncService.CourseRow("Bachelor of Science", 32, source),
                new OfficialAdmissionsCatalogSyncService.CourseRow("Diploma in Design", 24, source),
                new OfficialAdmissionsCatalogSyncService.CourseRow("Bachelor of Arts", null, source)
        ), rows);
    }

    @Test
    void keepsCourseListingsWhenTheSourceDoesNotPublishAnApsColumn() {
        String html = """
                <table>
                  <tr><th>Qualification</th><th>Duration</th></tr>
                  <tr><td>Bachelor of Commerce</td><td>3 years</td></tr>
                </table>
                """;

        List<OfficialAdmissionsCatalogSyncService.CourseRow> rows =
                OfficialAdmissionsCatalogSyncService.parseCourseRows(
                        html, URI.create("https://example.ac.za/programmes"));

        URI source = URI.create("https://example.ac.za/programmes");
        assertEquals(List.of(
                new OfficialAdmissionsCatalogSyncService.CourseRow("Bachelor of Commerce", null, source)
        ), rows);
    }

    @Test
    void parsesOnlyOfficialWitsCourseFinderLinksAsBrowseOnlyListings() {
        String html = """
                <ul>
                  <li>Bachelor of Commerce (<a href="/course-finder/undergraduate/clm/bcom/">General</a>)</li>
                  <li>Engineering, in a range of fields: <a href="/course-finder/undergraduate/ebe/civil-engineering/">Civil</a></li>
                  <li><a href="https://other.example/course-finder/undergraduate/fake/">Fake course</a></li>
                </ul>
                """;

        List<OfficialAdmissionsCatalogSyncService.CourseRow> rows =
                OfficialAdmissionsCatalogSyncService.parseBrowseableCourseLinks(
                        html, URI.create("https://www.wits.ac.za/undergraduate/academic-programmes/"), "wits.ac.za");

        assertEquals(List.of(
                new OfficialAdmissionsCatalogSyncService.CourseRow(
                        "Bachelor of Commerce (General)", null,
                        URI.create("https://www.wits.ac.za/course-finder/undergraduate/clm/bcom/")),
                new OfficialAdmissionsCatalogSyncService.CourseRow(
                        "Engineering - Civil", null,
                        URI.create("https://www.wits.ac.za/course-finder/undergraduate/ebe/civil-engineering/"))
        ), rows);
    }
}
