package com.futurepath.config;

import java.net.URI;
import java.util.List;

/**
 * Official institutional pages used by the automated application-date discovery.
 * Every URL is an official institutional website. The discovery service only reads
 * these pages (HTTPS, same official domain, robots.txt respected) and records the
 * result. No application dates are stored here; dates are only taken from the pages.
 */
public final class OfficialAdmissionsSources {

    private static final List<Source> FIRST_COHORT = List.of(
            new Source("UJ", URI.create("https://www.uj.ac.za/admission-aid/new/"), null, "uj.ac.za"),
            new Source("UCT", URI.create("https://undergrad.uct.ac.za/students/applications-admission-requirements/eligibility-admission"), null, "uct.ac.za"),
            new Source("WITS", URI.create("https://www.wits.ac.za/undergraduate/entry-requirements/"),
                    URI.create("https://www.wits.ac.za/undergraduate/academic-programmes/"), "wits.ac.za"),
            new Source("UP", URI.create("https://www.up.ac.za/faculty-of-humanities/important-information-prospective-students"), null, "up.ac.za"),
            new Source("UKZN", URI.create("https://applications.ukzn.ac.za/selection-procedure/undergraduate-selection-procedure/"), null, "ukzn.ac.za")
    );

    private static final List<Source> ADDITIONAL_INSTITUTIONS = List.of(
            new Source("UFS", URI.create("https://www.ufs.ac.za/apply"), null, "ufs.ac.za"),
            new Source("NWU", URI.create("https://www.nwu.ac.za/"), null, "nwu.ac.za"),
            new Source("NMU", URI.create("https://www.mandela.ac.za/Study-at-Mandela/Apply"), null, "mandela.ac.za"),
            new Source("UWC", URI.create("https://www.uwc.ac.za/"), null, "uwc.ac.za"),
            new Source("WSU", URI.create("https://www.wsu.ac.za/"), null, "wsu.ac.za"),
            new Source("SPU", URI.create("https://www.spu.ac.za/"), null, "spu.ac.za"),
            new Source("MUT", URI.create("https://www.mut.ac.za/apply"), null, "mut.ac.za"),
            new Source("TUT", URI.create("https://www.tut.ac.za/"), null, "tut.ac.za"),
            new Source("UL", URI.create("https://www.ul.ac.za/"), null, "ul.ac.za"),
            new Source("CPUT", URI.create("https://www.cput.ac.za/"), null, "cput.ac.za"),
            new Source("DUT", URI.create("https://www.dut.ac.za/"), null, "dut.ac.za"),
            new Source("UNIZULU", URI.create("https://www.unizulu.ac.za/"), null, "unizulu.ac.za"),
            new Source("SUN", URI.create("https://www.sun.ac.za/"), null, "sun.ac.za"),
            new Source("CUT", URI.create("https://www.cut.ac.za/"), null, "cut.ac.za"),
            new Source("RU", URI.create("https://www.ru.ac.za/"), null, "ru.ac.za"),
            new Source("SMU", URI.create("https://www.smu.ac.za/apply"), null, "smu.ac.za"),
            new Source("UFH", URI.create("https://www.ufh.ac.za/apply"), null, "ufh.ac.za"),
            new Source("UMP", URI.create("https://www.ump.ac.za/apply"), null, "ump.ac.za"),
            new Source("UNISA", URI.create("https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission"), null, "unisa.ac.za"),
            new Source("VUT", URI.create("https://www.vut.ac.za/apply"), null, "vut.ac.za"),
            new Source("UNIVEN", URI.create("https://www.univen.ac.za/"), null, "univen.ac.za"),
            new Source("CAO", URI.create("https://www.cao.ac.za/"), null, "cao.ac.za")
    );

    private OfficialAdmissionsSources() {
    }

    public static List<Source> firstCohort() {
        return FIRST_COHORT;
    }

    public static List<Source> all() {
        return java.util.stream.Stream.concat(FIRST_COHORT.stream(), ADDITIONAL_INSTITUTIONS.stream())
                .toList();
    }

    public record Source(String institutionCode, URI uri, URI courseListingUri, String allowedDomain) {
    }
}
