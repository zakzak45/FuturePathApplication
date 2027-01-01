package com.futurepath.repository;

import com.futurepath.entity.ApplicationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRequestRepository extends JpaRepository<ApplicationRequest, Long> {
    
    List<ApplicationRequest> findByStudentId(Long studentId);
    
    List<ApplicationRequest> findByStatus(ApplicationRequest.RequestStatus status);
    
    boolean existsByCoursePreferences_Id(Long courseId);
    
    List<ApplicationRequest> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    Optional<ApplicationRequest> findFirstByStudentIdOrderByCreatedAtDesc(Long studentId);
}
