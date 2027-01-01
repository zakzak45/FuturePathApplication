package com.futurepath.config;

import com.futurepath.entity.Institution.InstitutionType;

import java.util.ArrayList;
import java.util.List;

/**
 * Curated institution registry for public TVET colleges and registered private
 * higher education institutions. Names, provinces and websites come from the
 * DHET public TVET college list and DHET private institution registers.
 *
 * No application dates are stored here. Dates are only added through verified
 * cycles. Where an official website could not be confirmed, the website is left
 * empty and the import summary marks it for admin review.
 */
public final class InstitutionRegistry {

    public static final String DHET_TVET_SOURCE =
            "https://www.dhet.gov.za/RegionalOffices/educational-institutions/technical-vocational-education-and-training-colleges-tvet-colleges.html";
    public static final String DHET_REGISTERS_SOURCE =
            "https://www.dhet.gov.za/SitePages/DocRegisters.aspx";

    private InstitutionRegistry() {
    }

    public record Entry(
            String code,
            String name,
            InstitutionType type,
            String province,
            String websiteUrl,
            String applicationUrl,
            String sourceUrl,
            String registrationSourceUrl,
            boolean registrationVerified,
            String category) {
    }

    public static List<Entry> all() {
        List<Entry> entries = new ArrayList<>();
        entries.addAll(tvet());
        entries.addAll(privateInstitutions());
        return entries;
    }

    private static Entry tvet(String code, String name, String province, String website, String applyUrl) {
        String url = website == null ? null : "https://" + website;
        String apply = applyUrl == null ? url : applyUrl;
        return new Entry(code, name, InstitutionType.PUBLIC_TVET_COLLEGE, province, url, apply,
                DHET_TVET_SOURCE, DHET_TVET_SOURCE, true, "PUBLIC_TVET_COLLEGE");
    }

    private static Entry priv(String code, String name, String province, String website) {
        String url = website == null ? null : "https://" + website;
        return new Entry(code, name, InstitutionType.PRIVATE_HIGHER_EDUCATION_INSTITUTION, province, url, url,
                DHET_REGISTERS_SOURCE, DHET_REGISTERS_SOURCE, false, "REGISTERED_PRIVATE_HIGHER_EDUCATION");
    }

    /** All 50 public TVET colleges listed by DHET, by province. */
    public static List<Entry> tvet() {
        return List.of(
                // Eastern Cape (8)
                tvet("BCCT", "Buffalo City TVET College", "Eastern Cape", "bccollege.co.za", "https://bccollege.co.za/how-to-apply/"),
                tvet("EMCOL", "Eastcape Midlands TVET College", "Eastern Cape", "emcol.co.za", "https://emcol.co.za/index.php/how-to-apply/"),
                tvet("IKHALA", "Ikhala TVET College", "Eastern Cape", "ikhalacollege.co.za", null),
                tvet("INGWE", "Ingwe TVET College", "Eastern Cape", "ingwecollege.co.za", null),
                tvet("KHTC", "King Hintsa TVET College", "Eastern Cape", "khc.edu.za", "https://www.khc.edu.za/applications/apply-now/"),
                tvet("KSKTC", "King Sabata Dalindyebo TVET College", "Eastern Cape", "ksdcollege.edu.za", null),
                tvet("LOVEDALE", "Lovedale TVET College", "Eastern Cape", "lovedalecollege.co.za", null),
                tvet("PETC", "Port Elizabeth TVET College", "Eastern Cape", "pecollege.edu.za", "https://www.pecollege.edu.za/online-applications-2027-academic-year/"),
                // Free State (4)
                tvet("FMC", "Flavius Mareka TVET College", "Free State", "flaviusmareka.net", "https://flaviusmareka.net/how-to-apply-2/"),
                tvet("GOLDFIELDS", "Goldfields TVET College", "Free State", "goldfieldstvet.edu.za", "https://goldfieldstvet.edu.za/study/apply/online-application-2/"),
                tvet("MALUTI", "Maluti TVET College", "Free State", "malutifet.org.za", null),
                tvet("MOTHEO", "Motheo TVET College", "Free State", "motheotvet.edu.za", "https://www.motheotvet.edu.za/prospectus.html"),
                // Gauteng (8)
                tvet("CJTC", "Central Johannesburg TVET College", "Gauteng", "cjc.edu.za", "https://cjc.edu.za/new-students-online-application/"),
                tvet("EEC", "Ekurhuleni East TVET College", "Gauteng", "eec.edu.za", "https://eec.edu.za/new-students-online-applications/"),
                tvet("EWC", "Ekurhuleni West TVET College", "Gauteng", "ewc.edu.za", "https://www.ewc.edu.za/apply.html"),
                tvet("SEDCOL", "Sedibeng TVET College", "Gauteng", "sedcol.co.za", "https://sedcol.co.za/newapplication.aspx"),
                tvet("SWGC", "South West Gauteng TVET College", "Gauteng", "swgc.co.za", "https://www.swgc.co.za/study-with-us/online-applications-process/"),
                tvet("TNC", "Tshwane North TVET College", "Gauteng", "tnc.edu.za", "https://tnc.edu.za/how-to-apply"),
                tvet("TSC", "Tshwane South TVET College", "Gauteng", "tsc.edu.za", "https://tsc.edu.za/how-to-apply"),
                tvet("WESTCOL", "Western TVET College", "Gauteng", "westcol.co.za", "https://westcol.co.za/how-to-apply/"),
                // KwaZulu-Natal (9)
                tvet("COASTAL", "Coastal TVET College", "KwaZulu-Natal", "coastalkzn.co.za", null),
                tvet("ELANGENI", "Elangeni TVET College", "KwaZulu-Natal", "elangeni.edu.za", "https://www.elangeni.edu.za/application-process/"),
                tvet("ESAYIDI", "Esayidi TVET College", "KwaZulu-Natal", "esayiditvet.co.za", "https://esayiditvet.co.za/2025/registration-process/"),
                tvet("MAJUBA", "Majuba TVET College", "KwaZulu-Natal", "majuba.edu.za", null),
                tvet("MNAMBITHI", "Mnambithi TVET College", "KwaZulu-Natal", "mnambithicollege.co.za", null),
                tvet("MTHASHANA", "Mthashana TVET College", "KwaZulu-Natal", "mthashanacollege.co.za", "https://www.mthashanacollege.co.za/how-to-apply/"),
                tvet("THEKWINI", "Thekwini TVET College", "KwaZulu-Natal", "thekwinicollege.co.za", null),
                tvet("UMFOLOZI", "Umfolozi TVET College", "KwaZulu-Natal", "umfolozicollege.co.za", null),
                tvet("UTVET", "Umgungundlovu TVET College", "KwaZulu-Natal", "utvet.co.za", null),
                // Limpopo (7)
                tvet("CAPRICORN", "Capricorn TVET College", "Limpopo", "capricorncollege.edu.za", null),
                tvet("LEPHALALE", "Lephalale TVET College", "Limpopo", "lephalalefetcollege.co.za", null),
                tvet("LETABA", "Letaba TVET College", "Limpopo", "letabafet.co.za", null),
                tvet("MOPANI", "Mopani South East TVET College", "Limpopo", "mopanicollege.edu.za", "https://mopanicollege.edu.za/online-reg/"),
                tvet("SEKHUKHUNE", "Sekhukhune TVET College", "Limpopo", "sekhukhunetvet.edu.za", "https://www.sekhukhunetvet.edu.za/student-support/online-applications.html"),
                tvet("VHEMBE", "Vhembe TVET College", "Limpopo", "vhembefet.co.za", null),
                tvet("WATERBERG", "Waterberg TVET College", "Limpopo", "waterbergcollege.co.za", "https://waterbergcollege.co.za/application_process.php"),
                // Mpumalanga (3)
                tvet("EHLANZENI", "Ehlanzeni TVET College", "Mpumalanga", "ehlanzenicollege.co.za", null),
                tvet("GSCOL", "Gert Sibande TVET College", "Mpumalanga", "gscollege.edu.za", "https://gscollege.edu.za/apply-now/"),
                tvet("NKANGALA", "Nkangala TVET College", "Mpumalanga", "ntc.edu.za", "https://www.ntc.edu.za/apply.html"),
                // North West (3)
                tvet("ORBIT", "Orbit TVET College", "North West", "orbitcollege.co.za", "https://orbitcollege.co.za/apply.html"),
                tvet("TALETSO", "Taletso TVET College", "North West", "taletsofetcollege.co.za", null),
                tvet("VUSELELA", "Vuselela TVET College", "North West", "vuselelacollege.co.za", "https://vuselelacollege.co.za/how-to-apply"),
                // Northern Cape (2)
                tvet("NCRURAL", "Northern Cape Rural TVET College", "Northern Cape", "ncrfet.edu.za", null),
                tvet("NCURBAN", "Northern Cape Urban TVET College", "Northern Cape", "ncufetcollege.edu.za", null),
                // Western Cape (6)
                tvet("BOLAND", "Boland TVET College", "Western Cape", "bolandcollege.com", "https://bolandcollege.com/study-here/apply-now/"),
                tvet("CCT", "College of Cape Town", "Western Cape", "cct.edu.za", "https://cct.edu.za/admissions/application-process"),
                tvet("FALSEBAY", "False Bay TVET College", "Western Cape", "falsebaycollege.co.za", "https://falsebaycollege.co.za/study-here/apply-now/"),
                tvet("NORTHLINK", "Northlink TVET College", "Western Cape", "northlink.co.za", "https://www.northlink.co.za/apply/"),
                tvet("SCC", "South Cape TVET College", "Western Cape", "sccollege.co.za", null),
                tvet("WESTCOAST", "West Coast TVET College", "Western Cape", "westcoastcollege.co.za", "https://www.westcoastcollege.co.za/students/how-to-apply/")
        );
    }

    /**
     * Registered private higher education institutions. Entries only carry a
     * website where the official site could be confirmed. Registration still
     * needs admin verification against the DHET register.
     */
    public static List<Entry> privateInstitutions() {
        return List.of(
                priv("PRI001", "2 Oceans Graduate Institute (TOGI)", "Western Cape", null),
                priv("PRI002", "AAA School of Advertising", "Gauteng", "aaaschool.co.za"),
                priv("PRI003", "Academic Institute of Excellence (AIE)", "Gauteng", null),
                priv("PRI004", "Academy for Environmental Leadership SA", "Northern Cape", null),
                priv("PRI005", "Academy for Facility Management", "Gauteng", null),
                priv("PRI006", "Academy for Organisational Change", "Gauteng", null),
                priv("PRI007", "AFDA", "Gauteng", "afda.co.za"),
                priv("PRI008", "AFM Theological College", "Gauteng", null),
                priv("PRI009", "African Academy of Cinematic Arts", "Gauteng", null),
                priv("PRI010", "Belgium Campus iTversity", "Gauteng", null),
                priv("PRI011", "Berea College of Technology", "KwaZulu-Natal", null),
                priv("PRI012", "BHC School of Design", "Western Cape", null),
                priv("PRI013", "Boston City Campus & Business College", "Gauteng", "boston.ac.za"),
                priv("PRI014", "Cedar International Academy", "KwaZulu-Natal", null),
                priv("PRI015", "Centre for Creative Education", "Western Cape", null),
                priv("PRI016", "Cornerstone Institute", "Western Cape", "cornerstone.ac.za"),
                priv("PRI017", "Cornerstone Performance Solutions", "Gauteng", null),
                priv("PRI018", "Cranefield College", "Gauteng", "cranefield.ac.za"),
                priv("PRI019", "Damelin", "Gauteng", "damelin.co.za"),
                priv("PRI020", "Eduvos", "Gauteng", "eduvos.com"),
                priv("PRI021", "Emeris (The Independent Institute of Education)", "Western Cape", "emeris.ac.za"),
                priv("PRI022", "Engineering College of Science and Technology", "Gauteng", null),
                priv("PRI023", "Equine-Librium College", "Western Cape", null),
                priv("PRI024", "FEDISA", "Western Cape", "fedisa.ac.za"),
                priv("PRI025", "Felix Higher Education and Training", "KwaZulu-Natal", null),
                priv("PRI026", "Foundation for Professional Development", "Gauteng", "foundation.co.za"),
                priv("PRI027", "George Whitefield College", "Western Cape", null),
                priv("PRI028", "Health and Fitness Professionals Academy", "Gauteng", null),
                priv("PRI029", "Helderberg College of Higher Education", "Western Cape", null),
                priv("PRI030", "Inscape Education Group", "Gauteng", null),
                priv("PRI031", "Institute for Architecture and Design", "KwaZulu-Natal", null),
                priv("PRI032", "Institute of Accounting Science", "Gauteng", null),
                priv("PRI033", "Institute of Business Management", "Western Cape", null),
                priv("PRI034", "International Hotel School", "KwaZulu-Natal", "hotelschool.co.za"),
                priv("PRI035", "International Peace College South Africa", "Western Cape", null),
                priv("PRI036", "MANCOSA", "KwaZulu-Natal", "mancosa.co.za"),
                priv("PRI037", "Marematlou Training Institute", "Free State", null),
                priv("PRI038", "Masterstart Institute", "Western Cape", null),
                priv("PRI039", "Mediclinic", "Western Cape", null),
                priv("PRI040", "Milpark Education", "Western Cape", "milpark.ac.za"),
                priv("PRI041", "Moonstone Business School of Excellence", "Gauteng", null),
                priv("PRI042", "Mukhanyo Theological College", "Mpumalanga", null),
                priv("PRI043", "Netcare Education", "Gauteng", null),
                priv("PRI044", "Newbridge Graduate Institute", "Gauteng", null),
                priv("PRI045", "Novia One Group", "Gauteng", null),
                priv("PRI046", "Oakfields College", "Gauteng", null),
                priv("PRI047", "Potchefstroom Academy", "North West", "potchefstroomacademy.co.za"),
                priv("PRI048", "Production Management Institute of Southern Africa", "KwaZulu-Natal", null),
                priv("PRI049", "Regent Business School", "KwaZulu-Natal", "regent.ac.za"),
                priv("PRI050", "Richfield Graduate Institute of Technology", "Gauteng", "richfield.ac.za"),
                priv("PRI051", "Rosebank College", "Gauteng", "rosebankcollege.co.za"),
                priv("PRI052", "SAE Institute of South Africa", "Western Cape", "saecapetown.com"),
                priv("PRI053", "SANTS Private Higher Education Institution", "Gauteng", "sants.co.za"),
                priv("PRI054", "Southern Africa Bible College", "Gauteng", null),
                priv("PRI055", "Southern African Wildlife College", "Limpopo", null),
                priv("PRI056", "STADIO Higher Education", "Gauteng", "stadio.ac.za"),
                priv("PRI057", "Stellenbosch Academy of Design and Photography", "Western Cape", null),
                priv("PRI058", "Stenden South Africa", "Eastern Cape", null),
                priv("PRI059", "The Independent Institute of Education", "Gauteng", "iie.ac.za"),
                priv("PRI060", "The Invincible College", "Gauteng", null),
                priv("PRI061", "The Open Window", "Gauteng", "openwindow.co.za"),
                priv("PRI062", "The Swiss Hotel School SA", "Gauteng", null),
                priv("PRI063", "Theological Education by Extension College", "Gauteng", null),
                priv("PRI064", "Thulaganyo Nursing School", "North West", null),
                priv("PRI065", "Thutobopelo Nursing Academy", "Gauteng", null),
                priv("PRI066", "Trifocus Fitness Academy", "Gauteng", null),
                priv("PRI067", "TSIBA Education", "Western Cape", "tsiba.ac.za"),
                priv("PRI068", "Ukwazi School of Nursing", "Gauteng", null),
                priv("PRI069", "Union Bible Institute", "KwaZulu-Natal", null)
        );
    }
}
