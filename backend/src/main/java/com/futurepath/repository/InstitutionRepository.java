package com.futurepath.repository;

import com.futurepath.entity.Institution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InstitutionRepository extends JpaRepository<Institution, Long>,
        JpaSpecificationExecutor<Institution> {

    List<Institution> findByType(Institution.InstitutionType type);
    Optional<Institution> findByCode(String code);
    Optional<Institution> findByNameIgnoreCase(String name);
}
