package com.futurepath.config;

import com.futurepath.entity.Institution;
import com.futurepath.entity.Student;
import com.futurepath.entity.User;
import com.futurepath.repository.InstitutionRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final InstitutionRepository institutionRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;

    @Value("${app.demo.admin-email:}")
    private String adminEmail;

    @Value("${app.demo.admin-password:}")
    private String adminPassword;

    @Value("${app.demo.student-email:}")
    private String studentEmail;

    @Value("${app.demo.student-password:}")
    private String studentPassword;

    @Override
    public void run(String... args) {
        initializeInstitutions();
        if (userRepository.count() == 0) {
            initializeUsers();
        }
    }

    private void initializeUsers() {
        boolean hasAdminCredentials = hasText(adminEmail) && hasText(adminPassword);
        boolean hasStudentCredentials = hasText(studentEmail) && hasText(studentPassword);
        boolean hasAnyCredentials = hasText(adminEmail) || hasText(adminPassword)
                || hasText(studentEmail) || hasText(studentPassword);
        if (!hasAnyCredentials) {
            log.info("Skipping demo account initialization; demo credentials are not configured.");
            return;
        }
        if (!hasAdminCredentials || !hasStudentCredentials) {
            throw new IllegalStateException("Configure both demo account email/password pairs or leave all four unset.");
        }

        User admin = new User();
        admin.setEmail(adminEmail);
        admin.setPassword(adminPassword);
        admin.setName("FuturePath Admin");
        admin.setRole(User.UserRole.ADMIN);
        admin.setIsActive(true);

        User student = new User();
        student.setEmail(studentEmail);
        student.setPassword(studentPassword);
        student.setName("Test Student");
        student.setRole(User.UserRole.STUDENT);
        student.setIsActive(true);
        userRepository.saveAll(Arrays.asList(admin, student));

        Student testStudent = new Student();
        testStudent.setFirstName("Test");
        testStudent.setLastName("Student");
        testStudent.setEmail(studentEmail);
        testStudent.setPhoneNumber("0000000000");
        testStudent.setIdentityDocumentType("ID_OR_BIRTH_CERTIFICATE");
        testStudent.setIdNumber("0000000000000");
        testStudent.setSchoolName("Demo School");
        testStudent.setGradeLevel("Grade 12");
        testStudent.setProvince("KwaZulu-Natal");
        testStudent.setResidentialAddress("Demo address - do not use real information");
        studentRepository.save(testStudent);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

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

        Set<String> existingCodes = institutionRepository.findAll().stream()
                .map(Institution::getCode)
                .collect(Collectors.toSet());
        List<Institution> newChoices = institutions.stream()
                .filter(institution -> !existingCodes.contains(institution.getCode()))
                .toList();
        institutionRepository.saveAll(newChoices);
    }

    private Institution createInstitution(String name, String code, Institution.InstitutionType type) {
        Institution institution = new Institution();
        institution.setName(name);
        institution.setCode(code);
        institution.setType(type);
        return institution;
    }
}
