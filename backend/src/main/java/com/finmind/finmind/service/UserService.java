package com.finmind.finmind.service;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    // User Registration
    public User registerUser(User user) {

        if (user.getName() == null || user.getName().isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Full name is required"
            );
        }

        String email = user.getEmail();
        String mobileNumber = user.getMobileNumber();

        // Require exactly one registration method
        boolean hasEmail = email != null && !email.isBlank();
        boolean hasMobile = mobileNumber != null && !mobileNumber.isBlank();

        if (hasEmail == hasMobile) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Provide either email or mobile number, not both"
            );
        }

        // Normalize email
        if (hasEmail) {
            email = email.trim().toLowerCase(Locale.ROOT);

            if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a valid email address"
                );
            }

            if (userRepository.existsByEmail(email)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
                );
            }

            user.setEmail(email);
            user.setMobileNumber(null);
        }

        // Normalize mobile number
        if (hasMobile) {
            mobileNumber = mobileNumber.replaceAll("[\\s-]", "");

            if (mobileNumber.startsWith("+91")) {
                mobileNumber = mobileNumber.substring(3);
            }

            if (!mobileNumber.matches("^[6-9]\\d{9}$")) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a valid 10-digit Indian mobile number"
                );
            }

            if (userRepository.existsByMobileNumber(mobileNumber)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Mobile number is already registered"
                );
            }

            user.setMobileNumber(mobileNumber);
            user.setEmail(null);
        }

        // Validate password
        if (user.getPassword() == null || user.getPassword().length() < 8) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Password must contain at least 8 characters"
            );
        }

        // Encrypt password
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        return userRepository.save(user);
    }

    // User Login using email or mobile number
    public User loginUser(String identifier, String rawPassword) {

        if (identifier == null || identifier.isBlank()
                || rawPassword == null || rawPassword.isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Email/mobile number and password are required"
            );
        }

        identifier = identifier.trim();

        User user;

        if (identifier.contains("@")) {

            identifier = identifier.toLowerCase(Locale.ROOT);

            user = userRepository.findByEmail(identifier)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email/mobile number or password"
                ));

        } else {

            identifier = identifier.replaceAll("[\\s-]", "");

            if (identifier.startsWith("+91")) {
                identifier = identifier.substring(3);
            }

            user = userRepository.findByMobileNumber(identifier)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email/mobile number or password"
                ));
        }

        // Verify password
        System.out.println("PASSWORD MATCH: " +
    passwordEncoder.matches(rawPassword, user.getPassword()));
    if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid email/mobile number or password"
            );
        }

        return user;
    }
}