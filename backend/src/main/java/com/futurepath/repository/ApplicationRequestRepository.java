package com.futurepath.repository;

import com.futurepath.entity.ApplicationRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationRequestRepository extends JpaRepository<ApplicationRequest, Long> {
    
    List<ApplicationRequest> findByStudentId(Long studentId);
    
    List<ApplicationRequest> findByStatus(ApplicationRequest.RequestStatus status);
    
    List<ApplicationRequest> findByAdminAssigned(String adminName);
    
    List<ApplicationRequest> findByPaymentReceived(Boolean paymentReceived);
    
    List<ApplicationRequest> findByStudentIdOrderByCreatedAtDesc(Long studentId);
}
