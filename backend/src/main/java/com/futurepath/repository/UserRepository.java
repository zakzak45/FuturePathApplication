package com.futurepath.repository;

import com.futurepath.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);
    
    List<User> findByRole(User.UserRole role);
    
    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);
}
