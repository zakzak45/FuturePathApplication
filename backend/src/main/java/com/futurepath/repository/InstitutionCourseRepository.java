package com.futurepath.repository;

import com.futurepath.entity.InstitutionCourse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface InstitutionCourseRepository extends JpaRepository<InstitutionCourse, Long> {
    @Query("select course from InstitutionCourse course join fetch course.institution "
            + "order by course.institution.name, course.name")
    List<InstitutionCourse> findAllWithInstitution();

    List<InstitutionCourse> findByInstitutionIdOrderByNameAsc(Long institutionId);

    long countByInstitutionId(Long institutionId);
}
