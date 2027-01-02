package com.futurepath.repository;

import com.futurepath.entity.Institution;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InstitutionRepository extends JpaRepository<Institution, Long>,
        JpaSpecificationExecutor<Institution> {

    List<Institution> findByType(Institution.InstitutionType type);
    Optional<Institution> findByCode(String code);
    Optional<Institution> findByNameIgnoreCase(String name);

    @Query("""
            select institution.id
            from Institution institution
            where institution.type in :types
              and not exists (
                  select cycle.id
                  from InstitutionApplicationCycle cycle
                  where cycle.institution = institution
                    and cycle.archived = false
                    and cycle.intakeYear = :intakeYear
              )
            """)
    List<Long> findPublicInstitutionIdsWithoutCycleForIntakeYear(
            @Param("types") List<Institution.InstitutionType> types,
            @Param("intakeYear") int intakeYear);
}
