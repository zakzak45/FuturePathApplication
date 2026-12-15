package com.futurepath.config;

import java.net.URI;
import java.util.List;

public final class OfficialAdmissionsSources {
    private static final List<Source> FIRST_COHORT = List.of(
            new Source("UJ", URI.create("https://www.uj.ac.za/admission-aid/new/"), null, "uj.ac.za"),
            new Source("UCT", URI.create("https://undergrad.uct.ac.za/students/applications-admission-requirements/eligibility-admission"), null, "uct.ac.za"),
            new Source("WITS", URI.create("https://www.wits.ac.za/undergraduate/entry-requirements/"),
                    URI.create("https://www.wits.ac.za/undergraduate/academic-programmes/"), "wits.ac.za"),
            new Source("UP", URI.create("https://www.up.ac.za/faculty-of-humanities/important-information-prospective-students"), null, "up.ac.za"),
            new Source("UKZN", URI.create("https://applications.ukzn.ac.za/selection-procedure/undergraduate-selection-procedure/"), null, "ukzn.ac.za")
    );

    private OfficialAdmissionsSources() {
    }

    public static List<Source> firstCohort() {
        return FIRST_COHORT;
    }

    public record Source(String institutionCode, URI uri, URI courseListingUri, String allowedDomain) {
    }
}
