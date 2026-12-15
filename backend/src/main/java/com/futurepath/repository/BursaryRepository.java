package com.futurepath.repository;

import com.futurepath.entity.Bursary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BursaryRepository extends JpaRepository<Bursary, Long> {
    List<Bursary> findAllByOrderByNameAsc();
    boolean existsByNameIgnoreCase(String name);
}
