package com.futurepath.repository;

import com.futurepath.entity.ApplicationVerificationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationVerificationLogRepository extends JpaRepository<ApplicationVerificationLog, Long> {

    List<ApplicationVerificationLog> findTop100ByOrderByStartedAtDesc();

    List<ApplicationVerificationLog> findTop100ByInstitutionIdOrderByStartedAtDesc(Long institutionId);

    List<ApplicationVerificationLog> findTop100ByOutcomeNotOrderByStartedAtDesc(String outcome);
}
