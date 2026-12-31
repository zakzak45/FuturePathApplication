package com.futurepath.repository;

import com.futurepath.entity.ApplicationDateSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationDateSourceRepository extends JpaRepository<ApplicationDateSource, Long> {

    List<ApplicationDateSource> findTop50ByOrderByCheckedAtDesc();

    List<ApplicationDateSource> findTop50ByInstitutionIdOrderByCheckedAtDesc(Long institutionId);
}
