package com.futurepath.repository;

import com.futurepath.entity.InstitutionCourse;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InstitutionCourseRepository extends JpaRepository<InstitutionCourse, Long> {
    List<InstitutionCourse> findByInstitutionIdOrderByNameAsc(Long institutionId);
}
