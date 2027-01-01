package com.futurepath.repository;

import com.futurepath.entity.InstitutionApplicationCycle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InstitutionApplicationCycleRepository extends JpaRepository<InstitutionApplicationCycle, Long> {

    List<InstitutionApplicationCycle> findByInstitutionIdOrderByAcademicYearDescIntakeAscOpeningDateAsc(Long institutionId);

    List<InstitutionApplicationCycle> findByInstitutionIdIn(Collection<Long> institutionIds);

    Optional<InstitutionApplicationCycle> findByScopeKey(String scopeKey);

    boolean existsByScopeKeyAndIdNot(String scopeKey, Long id);

    List<InstitutionApplicationCycle> findByDateClassificationAndVerificationStatus(
            InstitutionApplicationCycle.DateClassification classification,
            InstitutionApplicationCycle.VerificationStatus verificationStatus);

    long countByInstitutionId(Long institutionId);
}
