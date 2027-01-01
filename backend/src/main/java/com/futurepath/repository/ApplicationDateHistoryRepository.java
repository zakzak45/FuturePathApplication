package com.futurepath.repository;

import com.futurepath.entity.ApplicationDateHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationDateHistoryRepository extends JpaRepository<ApplicationDateHistory, Long> {

    List<ApplicationDateHistory> findByCycleIdOrderByChangedAtDesc(Long cycleId);

    List<ApplicationDateHistory> findTop100ByInstitutionIdOrderByChangedAtDesc(Long institutionId);
}
