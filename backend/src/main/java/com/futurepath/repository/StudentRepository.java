package com.futurepath.repository;

import com.futurepath.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long> {
    
    Optional<Student> findByEmail(String email);

    Optional<Student> findByEmailIgnoreCase(String email);
    
    Optional<Student> findByIdNumber(String idNumber);

    Optional<Student> findByPhoneNumber(String phoneNumber);
    
    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);
    
    boolean existsByIdNumber(String idNumber);
}
