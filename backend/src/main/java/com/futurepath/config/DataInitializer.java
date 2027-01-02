package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.InstitutionCourse;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionCourseRepository;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
        initializeRequestChoices();
        provisionInitialAdmin();
    }

    private void initializeRequestChoices() {
        List<Institution> seeds = List.of(
                createInstitution("University of Johannesburg", "UJ", Institution.InstitutionType.UNIVERSITY),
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
                createInstitution("University of the Witwatersrand", "WITS", Institution.InstitutionType.UNIVERSITY),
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
        List<Institution> missing = seeds.stream()
                .filter(institution -> !existingCodes.contains(institution.getCode()))
                .toList();
        if (!missing.isEmpty()) {
            institutionRepository.saveAll(missing);
        }

        institutionRepository.findByCode("WITS").ifPresent(this::seedWitsCourses);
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

    private Institution createInstitution(String name, String code, Institution.InstitutionType type) {
        Institution institution = new Institution();
        institution.setName(name);
        institution.setCode(code);
        institution.setType(type);
        return institution;
    }
}
