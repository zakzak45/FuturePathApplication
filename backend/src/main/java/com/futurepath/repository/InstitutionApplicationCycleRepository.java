package com.futurepath.repository;

import com.futurepath.entity.InstitutionApplicationCycle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.Optional;

public interface InstitutionApplicationCycleRepository extends JpaRepository<InstitutionApplicationCycle, Long>,
        JpaSpecificationExecutor<InstitutionApplicationCycle> {

    @EntityGraph(attributePaths = "institution")
    List<InstitutionApplicationCycle> findByArchivedFalseAndOwnerTypeOrderByOpeningDateAsc(
            InstitutionApplicationCycle.OwnerType ownerType);

    @EntityGraph(attributePaths = "institution")
    List<InstitutionApplicationCycle> findByInstitutionIdAndArchivedFalse(Long institutionId);

    List<InstitutionApplicationCycle> findByArchivedFalseAndApplicationYear(int applicationYear);

    Optional<InstitutionApplicationCycle> findFirstByOwnerKeyAndApplicationYearAndIntakeYearAndCycleTypeAndCycleNameIgnoreCaseAndArchivedFalse(
            String ownerKey, int applicationYear, int intakeYear,
            InstitutionApplicationCycle.CycleType cycleType, String cycleName);

    boolean existsByOwnerKeyAndApplicationYearAndIntakeYearAndCycleTypeAndCycleNameIgnoreCase(
            String ownerKey, int applicationYear, int intakeYear,
            InstitutionApplicationCycle.CycleType cycleType, String cycleName);

    @EntityGraph(attributePaths = "institution")
    Page<InstitutionApplicationCycle> findAllByArchivedFalse(Pageable pageable);
}
