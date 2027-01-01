package com.futurepath.repository;

import com.futurepath.entity.InstitutionFollow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InstitutionFollowRepository extends JpaRepository<InstitutionFollow, Long> {

    Optional<InstitutionFollow> findByUserIdAndInstitutionId(Long userId, Long institutionId);

    List<InstitutionFollow> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<InstitutionFollow> findByInstitutionIdAndUnsubscribedAtIsNull(Long institutionId);

    Optional<InstitutionFollow> findByUnsubscribeToken(String unsubscribeToken);

    void deleteByUserId(Long userId);
}
