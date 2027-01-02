package com.futurepath.repository;

import com.futurepath.entity.InstitutionApplicationCycleHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InstitutionApplicationCycleHistoryRepository
        extends JpaRepository<InstitutionApplicationCycleHistory, Long> {
    List<InstitutionApplicationCycleHistory> findByCycleIdOrderByChangedAtDesc(Long cycleId);
}
