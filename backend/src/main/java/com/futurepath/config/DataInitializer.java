package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionApplicationCycle;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionApplicationCycleRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.time.LocalDate;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private static final String DHET_TVET_DIRECTORY = "https://www.dhet.gov.za/SitePages/TVETlinks.aspx";
    private static final String DHET_UNIVERSITY_DIRECTORY =
            "https://www.dhet.gov.za/SitePages/UniversitiesinSA.aspx";
    private static final Map<String, String> OFFICIAL_UNIVERSITY_WEBSITES = Map.ofEntries(
            Map.entry("CPUT", "https://www.cput.ac.za/"),
            Map.entry("CUT", "https://www.cut.ac.za/"),
            Map.entry("DUT", "https://www.dut.ac.za/"),
            Map.entry("MUT", "https://www.mut.ac.za/"),
            Map.entry("NMU", "https://www.mandela.ac.za/"),
            Map.entry("NWU", "https://www.nwu.ac.za/"),
            Map.entry("RU", "https://www.ru.ac.za/"),
            Map.entry("SMU", "https://www.smu.ac.za/"),
            Map.entry("SPU", "https://www.spu.ac.za/"),
            Map.entry("SUN", "https://www.sun.ac.za/"),
            Map.entry("TUT", "https://www.tut.ac.za/"),
            Map.entry("UCT", "https://www.uct.ac.za/"),
            Map.entry("UFH", "https://www.ufh.ac.za/"),
            Map.entry("UJ", "https://www.uj.ac.za/"),
            Map.entry("UKZN", "https://www.ukzn.ac.za/"),
            Map.entry("UL", "https://www.ul.ac.za/"),
            Map.entry("UMP", "https://www.ump.ac.za/"),
            Map.entry("UP", "https://www.up.ac.za/"),
            Map.entry("UNISA", "https://www.unisa.ac.za/"),
            Map.entry("UFS", "https://www.ufs.ac.za/"),
            Map.entry("UWC", "https://www.uwc.ac.za/"),
            Map.entry("WITS", "https://www.wits.ac.za/"),
            Map.entry("VUT", "https://www.vut.ac.za/"),
            Map.entry("UNIZULU", "https://www.unizulu.ac.za/"),
            Map.entry("WSU", "https://www.wsu.ac.za/"),
            Map.entry("UNIVEN", "https://www.univen.ac.za/"));

    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository institutionCourseRepository;
    private final InstitutionApplicationCycleRepository cycleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.admin-email:}")
    private String initialAdminEmail;

    @Value("${app.demo.admin-password:}")
    private String initialAdminPassword;

    @Override
    public void run(String... args) {
        initializeRequestChoices();
        initializeApplicationCycles();
        provisionInitialAdmin();
    }

    private void initializeRequestChoices() {
        List<Institution> seeds = List.of(
                createUjInstitution(),
                createTvetCollege("Buffalo City TVET College", "TVET-BC", "Eastern Cape", "https://www.bccollege.co.za/"),
                createTvetCollege("Eastcape Midlands TVET College", "TVET-EMC", "Eastern Cape", "https://www.emcol.co.za/"),
                createTvetCollege("Ikhala TVET College", "TVET-IKH", "Eastern Cape", "https://www.ikhalacollege.co.za/"),
                createTvetCollege("Ingwe TVET College", "TVET-ING", "Eastern Cape", "https://www.ingwecollege.co.za/"),
                createTvetCollege("King Hintsa TVET College", "TVET-KH", "Eastern Cape", "https://www.kinghintsacollege.edu.za/"),
                createTvetCollege("King Sabata Dalindyebo TVET College", "TVET-KSD", "Eastern Cape", "https://www.ksdcollege.edu.za/"),
                createTvetCollege("Lovedale TVET College", "TVET-LOV", "Eastern Cape", "https://www.lovedalecollege.co.za/"),
                createTvetCollege("Port Elizabeth TVET College", "TVET-PE", "Eastern Cape", "https://www.pecollege.edu.za/"),
                createTvetCollege("Flavius Mareka TVET College", "TVET-FM", "Free State", null),
                createTvetCollege("Goldfields TVET College", "TVET-GF", "Free State", "https://www.goldfieldsfet.edu.za/"),
                createTvetCollege("Maluti TVET College", "TVET-MAL", "Free State", "https://www.malutifet.org.za/"),
                createTvetCollege("Motheo TVET College", "TVET-MOT", "Free State", "https://www.motheotvet.co.za/"),
                createTvetCollege("Central Johannesburg TVET College", "TVET-CJC", "Gauteng", "https://www.cjc.co.za/"),
                createTvetCollege("Ekurhuleni East TVET College", "TVET-EEC", "Gauteng", "https://www.eec.edu.za/"),
                createTvetCollege("Ekurhuleni West TVET College", "TVET-EWC", "Gauteng", "https://www.ewc.edu.za/"),
                createTvetCollege("Sedibeng TVET College", "TVET-SED", "Gauteng", "https://www.sedcol.co.za/"),
                createTvetCollege("South West Gauteng TVET College", "TVET-SWGC", "Gauteng", "https://www.swgc.co.za/"),
                createTvetCollege("Tshwane North TVET College", "TVET-TNC", "Gauteng", "https://www.tnc4fet.co.za/"),
                createTvetCollege("Tshwane South TVET College", "TVET-TSC", "Gauteng", "https://www.tsc.edu.za/"),
                createTvetCollege("Western TVET College", "TVET-WEST", "Gauteng", "https://www.westcol.co.za/"),
                createTvetCollege("Coastal TVET College", "TVET-COAST", "KwaZulu-Natal", "https://www.coastalkzn.cao.za/"),
                createTvetCollege("Elangeni TVET College", "TVET-ELA", "KwaZulu-Natal", "https://www.efet.co.za/"),
                createTvetCollege("Esayidi TVET College", "TVET-ESA", "KwaZulu-Natal", "https://www.esayidifet.co.za/"),
                createTvetCollege("Majuba TVET College", "TVET-MAJ", "KwaZulu-Natal", "https://www.majuba.edu.za/"),
                createTvetCollege("Mnambithi TVET College", "TVET-MNA", "KwaZulu-Natal", "https://www.mnambithicollege.co.za/"),
                createTvetCollege("Mthashana TVET College", "TVET-MTH", "KwaZulu-Natal", "https://www.mthashanafet.co.za/"),
                createTvetCollege("Thekwini TVET College", "TVET-THEK", "KwaZulu-Natal", "https://www.thekwinicollege.co.za/"),
                createTvetCollege("Umfolozi TVET College", "TVET-UMF", "KwaZulu-Natal", "https://www.umfolozicollege.co.za/"),
                createTvetCollege("Umgungundlovu TVET College", "TVET-UGU", "KwaZulu-Natal", "https://www.ufetc.edu.za/"),
                createTvetCollege("Capricorn TVET College", "TVET-CAP", "Limpopo", "https://www.capricorncollege.edu.za/"),
                createTvetCollege("Lephalale TVET College", "TVET-LEP", "Limpopo", "https://www.lephalalefetcollege.co.za/"),
                createTvetCollege("Letaba TVET College", "TVET-LET", "Limpopo", "https://www.letabafet.co.za/"),
                createTvetCollege("Mopani South East TVET College", "TVET-MSE", "Limpopo", "https://www.mopanicollege.edu.za/"),
                createTvetCollege("Sekhukhune TVET College", "TVET-SEKH", "Limpopo", "https://www.sekfetcol.co.za/"),
                createTvetCollege("Vhembe TVET College", "TVET-VHEM", "Limpopo", "https://www.vhembefet.co.za/"),
                createTvetCollege("Waterberg TVET College", "TVET-WAT", "Limpopo", "https://www.waterbergcollege.co.za/"),
                createTvetCollege("Ehlanzeni TVET College", "TVET-EHL", "Mpumalanga", "https://www.ehlanzenicollege.co.za/"),
                createTvetCollege("Gert Sibande TVET College", "TVET-GS", "Mpumalanga", "https://www.gscollege.co.za/"),
                createTvetCollege("Nkangala TVET College", "TVET-NKAN", "Mpumalanga", "https://www.nkangalafet.edu.za/"),
                createTvetCollege("Northern Cape Rural TVET College", "TVET-NCR", "Northern Cape", "https://www.ncrfet.edu.za/"),
                createTvetCollege("Northern Cape Urban TVET College", "TVET-NCU", "Northern Cape", "https://www.ncufetcollege.edu.za/"),
                createTvetCollege("ORBIT TVET College", "TVET-ORBIT", "North West", "https://www.orbitcollege.co.za/"),
                createTvetCollege("Taletso TVET College", "TVET-TAL", "North West", "https://www.taletsofetcollege.co.za/"),
                createTvetCollege("Vuselela TVET College", "TVET-VUSE", "North West", "https://www.vuselelacollege.co.za/"),
                createTvetCollege("Boland TVET College", "TVET-BOL", "Western Cape", "https://www.bolandcollege.com/"),
                createTvetCollege("College of Cape Town for TVET", "TVET-CCT", "Western Cape", "https://www.cct.edu.za/"),
                createTvetCollege("False Bay TVET College", "TVET-FB", "Western Cape", "https://www.falsebaycollege.co.za/"),
                createTvetCollege("Northlink TVET College", "TVET-NL", "Western Cape", "https://www.northlink.co.za/"),
                createTvetCollege("South Cape TVET College", "TVET-SC", "Western Cape", "https://www.sccollege.co.za/"),
                createTvetCollege("West Coast TVET College", "TVET-WC", "Western Cape", "https://www.westcoastcollege.co.za/"),
                createInstitution("University of the Free State", "UFS", Institution.InstitutionType.UNIVERSITY),
                createInstitution("North-West University", "NWU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Nelson Mandela University", "NMU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of the Western Cape", "UWC", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Walter Sisulu University", "WSU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Sol Plaatje University", "SPU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Mangosuthu University of Technology", "MUT", Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY),
                createInstitution("University of Pretoria", "UP", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Tshwane University of Technology", "TUT", Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY),
                createInstitution("University of Limpopo", "UL", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Cape Town", "UCT", Institution.InstitutionType.UNIVERSITY),
                createWitsInstitution(),
                createInstitution("Cape Peninsula University of Technology", "CPUT", Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY),
                createInstitution("University of KwaZulu-Natal", "UKZN", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Durban University of Technology", "DUT", Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY),
                createInstitution("University of Zululand", "UNIZULU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Stellenbosch University", "SUN", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Central University of Technology", "CUT", Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY),
                createInstitution("Rhodes University", "RU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Sefako Makgatho Health Sciences University", "SMU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Fort Hare", "UFH", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Mpumalanga", "UMP", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of South Africa", "UNISA", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Vaal University of Technology", "VUT", Institution.InstitutionType.UNIVERSITY_OF_TECHNOLOGY),
                createInstitution("University of Venda", "UNIVEN", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Central Applications Office", "CAO", Institution.InstitutionType.CAO)
        );

        List<Institution> existingInstitutions = institutionRepository.findAll();
        Map<String, Institution> existingByCode = existingInstitutions.stream()
                .collect(Collectors.toMap(Institution::getCode, institution -> institution));
        Set<String> existingCodes = existingByCode.keySet();
        Set<String> existingNames = existingInstitutions.stream()
                .map(Institution::getName)
                .filter(Objects::nonNull)
                .map(this::normalizeInstitutionName)
                .collect(Collectors.toSet());
        List<Institution> classificationUpdates = seeds.stream()
                .filter(seed -> existingByCode.containsKey(seed.getCode()))
                .filter(seed -> {
                    Institution existing = existingByCode.get(seed.getCode());
                    return Objects.equals(existing.getName(), seed.getName())
                            && existing.getType() != seed.getType();
                })
                .map(seed -> {
                    Institution existing = existingByCode.get(seed.getCode());
                    existing.setType(seed.getType());
                    return existing;
                })
                .toList();
        if (!classificationUpdates.isEmpty()) {
            institutionRepository.saveAll(classificationUpdates);
        }
        List<Institution> missing = new ArrayList<>();
        for (Institution seed : seeds) {
            if (existingCodes.contains(seed.getCode())) {
                continue;
            }
            if (!existingNames.add(normalizeInstitutionName(seed.getName()))) {
                log.info("Skipping duplicate institution seed with existing name '{}'.", seed.getName());
                continue;
            }
            missing.add(seed);
        }
        if (!missing.isEmpty()) {
            institutionRepository.saveAll(missing);
        }

        institutionRepository.findByCode("WITS").ifPresent(wits -> {
            ensureWitsLocation(wits);
            seedWitsCourses(wits);
        });
    }

    private Institution createWitsInstitution() {
        Institution institution = createInstitution(
                "University of the Witwatersrand", "WITS", Institution.InstitutionType.UNIVERSITY);
        institution.setCity("Johannesburg");
        institution.setProvince("Gauteng");
        institution.setWebsiteUrl("https://www.wits.ac.za/");
        institution.setApplicationUrl("https://www.wits.ac.za/applications/");
        institution.setApplicationPortalName("Wits online application");
        institution.setOfficialAdmissionsUrl("https://www.wits.ac.za/undergraduate/apply-to-wits/");
        return institution;
    }

    private void ensureWitsLocation(Institution institution) {
        boolean changed = false;
        if (!"Johannesburg".equals(institution.getCity())) {
            institution.setCity("Johannesburg");
            changed = true;
        }
        if (!"Gauteng".equals(institution.getProvince())) {
            institution.setProvince("Gauteng");
            changed = true;
        }
        if (institution.getWebsiteUrl() == null) {
            institution.setWebsiteUrl("https://www.wits.ac.za/");
            changed = true;
        }
        if (institution.getApplicationUrl() == null) {
            institution.setApplicationUrl("https://www.wits.ac.za/applications/");
            changed = true;
        }
        if (institution.getApplicationPortalName() == null) {
            institution.setApplicationPortalName("Wits online application");
            changed = true;
        }
        if (institution.getOfficialAdmissionsUrl() == null) {
            institution.setOfficialAdmissionsUrl("https://www.wits.ac.za/undergraduate/apply-to-wits/");
            changed = true;
        }
        if (changed) {
            institutionRepository.save(institution);
        }
    }

    private void seedWitsCourses(Institution institution) {
        Set<String> existingNames = institutionCourseRepository
                .findByInstitutionIdOrderByNameAsc(institution.getId()).stream()
                .map(course -> course.getName().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        List<InstitutionCourse> missing = List.of(
                "Bachelor of Commerce (Accounting)",
                "Bachelor of Commerce (General)",
                "Bachelor of Commerce (Economics)"
        ).stream()
                .filter(name -> !existingNames.contains(name.toLowerCase(Locale.ROOT)))
                .map(name -> {
                    InstitutionCourse course = new InstitutionCourse();
                    course.setInstitution(institution);
                    course.setName(name);
                    return course;
                })
                .toList();
        if (!missing.isEmpty()) {
            institutionCourseRepository.saveAll(missing);
        }
    }

    private Institution createUjInstitution() {
        Institution institution = createInstitution(
                "University of Johannesburg", "UJ", Institution.InstitutionType.UNIVERSITY);
        institution.setProvince("Gauteng");
        institution.setCity("Johannesburg");
        institution.setWebsiteUrl("https://www.uj.ac.za/");
        institution.setApplicationUrl("https://www.uj.ac.za/admission-aid/apply/");
        institution.setOfficialAdmissionsUrl("https://www.uj.ac.za/admission-aid/undergraduate/");
        return institution;
    }

    private Institution createTvetCollege(String name, String code, String province, String websiteUrl) {
        Institution institution = createInstitution(name, code, Institution.InstitutionType.PUBLIC_TVET_COLLEGE);
        institution.setProvince(province);
        institution.setWebsiteUrl(websiteUrl);
        institution.setRegistrationSourceUrl(DHET_TVET_DIRECTORY);
        institution.setRegistrationVerified(true);
        return institution;
    }

    private void initializeApplicationCycles() {
        institutionRepository.findByCode("UJ").ifPresent(institution -> seedCycle(
                institution,
                InstitutionApplicationCycle.OwnerType.INSTITUTION,
                2026,
                2027,
                InstitutionApplicationCycle.CycleType.MAIN,
                "Undergraduate applications",
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 10, 31),
                "https://www.uj.ac.za/admission-aid/undergraduate/"));

        institutionRepository.findByCode("WITS").ifPresent(institution -> seedCycle(
                institution,
                InstitutionApplicationCycle.OwnerType.INSTITUTION,
                2027,
                2028,
                InstitutionApplicationCycle.CycleType.MAIN,
                "Undergraduate applications",
                LocalDate.of(2027, 3, 1),
                null,
                "https://www.wits.ac.za/undergraduate/apply-to-wits/"));

        seedCycle(null, InstitutionApplicationCycle.OwnerType.NSFAS, 2025, 2026,
                InstitutionApplicationCycle.CycleType.NSFAS, "2026 funding applications",
                LocalDate.of(2025, 9, 16), LocalDate.of(2025, 11, 15),
                "https://www.nsfas.org.za/content/media-releases/Media%20Statement.%2019.12.2025.docx%20final%20(003).pdf");
        seedCycle(null, InstitutionApplicationCycle.OwnerType.NSFAS, 2026, 2027,
                InstitutionApplicationCycle.CycleType.NSFAS, "2027 funding applications",
                LocalDate.of(2026, 9, 18), LocalDate.of(2026, 10, 31),
                "https://www.nsfas.org.za/content/downloads/NSFAS_2027_Applications_A4_Posters%20(Final).pdf");
    }

    private void seedCycle(
            Institution institution, InstitutionApplicationCycle.OwnerType ownerType,
            int applicationYear, int intakeYear, InstitutionApplicationCycle.CycleType cycleType,
            String cycleName, LocalDate openingDate, LocalDate closingDate, String sourceUrl) {
        String ownerKey = ownerType == InstitutionApplicationCycle.OwnerType.NSFAS
                ? "NSFAS" : "INSTITUTION:" + institution.getId();
        if (cycleRepository.existsByOwnerKeyAndApplicationYearAndIntakeYearAndCycleTypeAndCycleNameIgnoreCase(
                ownerKey, applicationYear, intakeYear, cycleType, cycleName)) {
            return;
        }
        InstitutionApplicationCycle cycle = new InstitutionApplicationCycle();
        cycle.setInstitution(institution);
        cycle.setOwnerType(ownerType);
        cycle.setOwnerKey(ownerKey);
        cycle.setApplicationYear(applicationYear);
        cycle.setIntakeYear(intakeYear);
        cycle.setCycleType(cycleType);
        cycle.setCycleName(cycleName);
        cycle.setOpeningDate(openingDate);
        cycle.setClosingDate(closingDate);
        cycle.setOfficialSourceUrl(sourceUrl);
        cycle.setLastVerifiedAt(LocalDate.of(2027, 1, 2));
        cycle.setReminderDaysBefore("14,7,3");
        cycleRepository.save(cycle);
    }

    private void provisionInitialAdmin() {
        boolean emailConfigured = hasText(initialAdminEmail);
        boolean passwordConfigured = hasText(initialAdminPassword);
        if (emailConfigured != passwordConfigured) {
            throw new IllegalStateException("Initial administrator email and password must both be configured.");
        }
        if (!emailConfigured) {
            log.info("Initial administrator credentials not configured. Skipping provisioning.");
            return;
        }

        String email = initialAdminEmail.trim().toLowerCase(Locale.ROOT);
        var existingUser = userRepository.findByEmailIgnoreCase(email);
        if (existingUser.isPresent()) {
            if (existingUser.get().getRole() != User.UserRole.ADMIN) {
                throw new IllegalStateException(
                        "Configured administrator email already belongs to a non-admin account.");
            }
            log.info("Initial administrator already exists. No changes made.");
            return;
        }

        User admin = new User();
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(initialAdminPassword));
        admin.setName("FuturePath Administrator");
        admin.setRole(User.UserRole.ADMIN);
        admin.setIsActive(true);
        admin.setEmailVerified(true);
        admin.setTwoFactorEnabled(false);
        userRepository.save(admin);
        log.info("Initial administrator provisioned successfully.");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String normalizeInstitutionName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    private Institution createInstitution(String name, String code, Institution.InstitutionType type) {
        Institution institution = new Institution();
        institution.setName(name);
        institution.setCode(code);
        institution.setType(type);
        String websiteUrl = OFFICIAL_UNIVERSITY_WEBSITES.get(code);
        if (websiteUrl != null) {
            institution.setWebsiteUrl(websiteUrl);
            institution.setRegistrationSourceUrl(DHET_UNIVERSITY_DIRECTORY);
            institution.setRegistrationVerified(true);
        }
        return institution;
    }
}
