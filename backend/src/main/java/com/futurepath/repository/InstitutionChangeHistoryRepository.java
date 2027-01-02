package com.futurepath.repository;

import com.futurepath.entity.InstitutionChangeHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InstitutionChangeHistoryRepository extends JpaRepository<InstitutionChangeHistory, Long> {
    List<InstitutionChangeHistory> findByInstitutionIdOrderByChangedAtDesc(Long institutionId);
}
