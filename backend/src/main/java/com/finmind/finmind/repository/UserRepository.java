package com.finmind.finmind.repository;

import com.finmind.finmind.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // Find user using email
    Optional<User> findByEmail(String email);

    // Find user using mobile number
    Optional<User> findByMobileNumber(String mobileNumber);

    // Check whether email already exists
    boolean existsByEmail(String email);

    // Check whether mobile number already exists
    boolean existsByMobileNumber(String mobileNumber);

    // Find user using either email or mobile number
    Optional<User> findByEmailOrMobileNumber(String email, String mobileNumber);
}