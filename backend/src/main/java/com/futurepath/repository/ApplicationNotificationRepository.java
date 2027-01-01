package com.futurepath.repository;

import com.futurepath.entity.ApplicationNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationNotificationRepository extends JpaRepository<ApplicationNotification, Long> {

    Optional<ApplicationNotification> findByEventKey(String eventKey);

    boolean existsByEventKey(String eventKey);

    List<ApplicationNotification> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<ApplicationNotification> findByStatusOrderByCreatedAtAsc(String status);

    List<ApplicationNotification> findByCycleIdAndStatus(Long cycleId, String status);
}
