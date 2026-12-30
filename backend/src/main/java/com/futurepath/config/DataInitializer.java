
package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.ApsMarkBand;
import com.futurepath.entity.CourseSubjectRequirement;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.User;

import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final InstitutionRepository institutionRepository;
    private final InstitutionCourseRepository institutionCourseRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.demo.admin-email:}")
    private String initialAdminEmail;

    @Value("${app.demo.admin-password:}")
    private String initialAdminPassword;

    @Override
    public void run(String... args) {

        initializeInstitutions();

        provisionInitialAdmin();
    }

    // ==========================================
    // INITIAL ADMINISTRATOR PROVISIONING
    // ==========================================

    private void provisionInitialAdmin() {

        boolean emailConfigured = hasText(initialAdminEmail);
        boolean passwordConfigured = hasText(initialAdminPassword);

        if (emailConfigured != passwordConfigured) {
            throw new IllegalStateException(
                    "Initial administrator email and password must both be configured."
            );
        }

        if (!emailConfigured) {
            log.info(
                    "Initial administrator credentials not configured. Skipping provisioning."
            );
            return;
        }

        String email = initialAdminEmail.trim().toLowerCase(Locale.ROOT);

        var existingUser = userRepository.findByEmailIgnoreCase(email);

        if (existingUser.isPresent()) {

            User user = existingUser.get();

            if (user.getRole() != User.UserRole.ADMIN) {
                throw new IllegalStateException(
                        "Configured administrator email already belongs to a non-admin account."
                );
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

    // ==========================================
    // INSTITUTION INITIALIZATION
    // ==========================================

    private void initializeInstitutions() {

        List<Institution> institutions = List.of(

                createInstitution("University of Johannesburg", "UJ", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of the Free State", "UFS", Institution.InstitutionType.UNIVERSITY),
                createInstitution("North-West University", "NWU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Nelson Mandela University", "NMU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of the Western Cape", "UWC", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Walter Sisulu University", "WSU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Sol Plaatje University", "SPU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Mangosuthu University of Technology", "MUT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Pretoria", "UP", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Tshwane University of Technology", "TUT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Limpopo", "UL", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Cape Town", "UCT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of the Witwatersrand", "WITS", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Cape Peninsula University of Technology", "CPUT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of KwaZulu-Natal", "UKZN", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Durban University of Technology", "DUT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Zululand", "UNIZULU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Stellenbosch University", "SUN", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Central University of Technology", "CUT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Rhodes University", "RU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Sefako Makgatho Health Sciences University", "SMU", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Fort Hare", "UFH", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Mpumalanga", "UMP", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of South Africa", "UNISA", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Vaal University of Technology", "VUT", Institution.InstitutionType.UNIVERSITY),
                createInstitution("University of Venda", "UNIVEN", Institution.InstitutionType.UNIVERSITY),
                createInstitution("Central Applications Office", "CAO", Institution.InstitutionType.CAO)
        );

        Map<String, String> admissionsSources =
                OfficialAdmissionsSources.firstCohort().stream()
                        .collect(Collectors.toMap(
                                OfficialAdmissionsSources.Source::institutionCode,
                                source -> source.uri().toString()
                        ));

        institutions.forEach(institution ->
                institution.setOfficialAdmissionsUrl(
                        admissionsSources.get(institution.getCode())
                )
        );

        institutions.forEach(institution ->
                institution.setAdmissionsSourceStatus(
                        admissionsSources.containsKey(institution.getCode())
                                ? "NOT_CHECKED"
                                : "NOT_CONFIGURED"
                )
        );

        institutions.stream()
                .filter(institution -> "WITS".equals(institution.getCode()))
                .forEach(this::configureWitsApsRules);

        Map<String, Institution> existingByCode =
                institutionRepository.findAll().stream()
                        .collect(Collectors.toMap(
                                Institution::getCode,
                                institution -> institution
                        ));

        List<Institution> changed = institutions.stream()
                .map(institution -> {

                    Institution existing =
                            existingByCode.get(institution.getCode());

                    if (existing == null) {
                        return institution;
                    }

                    boolean sourceChanged =
                            !Objects.equals(
                                    existing.getOfficialAdmissionsUrl(),
                                    institution.getOfficialAdmissionsUrl()
                            );

                    if (sourceChanged) {

                        existing.setOfficialAdmissionsUrl(
                                institution.getOfficialAdmissionsUrl()
                        );

                        existing.setAdmissionsSourceCheckedAt(null);

                        existing.setAdmissionsSourceStatus(
                                institution.getAdmissionsSourceStatus()
                        );

                        existing.setAdmissionsSourceMessage(null);
                    }

                    if ("WITS".equals(existing.getCode())) {

                        configureWitsApsRules(existing);

                        return existing;
                    }

                    if (sourceChanged) {
                        return existing;
                    }

                    if (existing.getAdmissionsSourceStatus() == null) {

                        existing.setAdmissionsSourceStatus(
                                institution.getAdmissionsSourceStatus()
                        );

                        return existing;
                    }

                    return null;
                })
                .filter(Objects::nonNull)
                .toList();

        institutionRepository.saveAll(changed);

        institutionRepository.findByCode("WITS")
                .ifPresent(this::seedVerifiedWitsCourses);
    }

    // ==========================================
    // WITS APS CONFIGURATION
    // ==========================================

    private void configureWitsApsRules(Institution institution) {

        institution.setApsRulesVerified(true);

        institution.setApsSubjectsToCount(7);

        institution.setLifeOrientationCounts(true);

        institution.setApsMarkBands(List.of(

                new ApsMarkBand(0, 39, 0),
                new ApsMarkBand(40, 49, 3),
                new ApsMarkBand(50, 59, 4),
                new ApsMarkBand(60, 69, 5),
                new ApsMarkBand(70, 79, 6),
                new ApsMarkBand(80, 89, 7),
                new ApsMarkBand(90, 100, 8)

        ));
    }

    // ==========================================
    // WITS COURSE SEEDING
    // ==========================================

    private void seedVerifiedWitsCourses(Institution institution) {

        Map<String, InstitutionCourse> existingByName =
                institutionCourseRepository
                        .findByInstitutionIdOrderByNameAsc(institution.getId())
                        .stream()
                        .collect(Collectors.toMap(
                                course -> course.getName()
                                        .toLowerCase(Locale.ROOT),
                                course -> course
                        ));

        for (WitsCourseData courseData : List.of(

                new WitsCourseData(
                        "Bachelor of Commerce (Accounting)",
                        38,
                        "https://www.wits.ac.za/course-finder/undergraduate/clm/accounting/"
                ),

                new WitsCourseData(
                        "Bachelor of Commerce (General)",
                        38,
                        "https://www.wits.ac.za/course-finder/undergraduate/clm/bcom/"
                ),

                new WitsCourseData(
                        "Bachelor of Commerce (Economics)",
                        38,
                        "https://www.wits.ac.za/course-finder/undergraduate/clm/economics/"
                )

        )) {

            InstitutionCourse course =
                    existingByName.get(
                            courseData.name().toLowerCase(Locale.ROOT)
                    );

            if (course != null && course.isRequirementsVerified()) {
                continue;
            }

            if (course == null) {

                course = new InstitutionCourse();

                course.setInstitution(institution);

                course.setName(courseData.name());
            }

            course.setMinimumAps(courseData.minimumAps());

            course.setOfficialSourceUrl(courseData.sourceUrl());

            course.setRequirementsVerified(true);

            course.setRequirementsSourceCheckedAt(Instant.now());

            course.setSubjectRequirements(new ArrayList<>(List.of(

                    new CourseSubjectRequirement("English", 60),

                    new CourseSubjectRequirement("Mathematics", 60)

            )));

            institutionCourseRepository.save(course);
        }
    }



    private record WitsCourseData(
            String name,
            int minimumAps,
            String sourceUrl
    ) {
    }


    private Institution createInstitution(
            String name,
            String code,
            Institution.InstitutionType type
    ) {

        Institution institution = new Institution();

        institution.setName(name);

        institution.setCode(code);

        institution.setType(type);

        return institution;
    }
}
