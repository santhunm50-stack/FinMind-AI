package com.finmind.finmind.controller;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.OtpVerification;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.OtpVerificationRepository;
import com.finmind.finmind.repository.UserRepository;
import com.finmind.finmind.service.EmailOtpService;
import com.finmind.finmind.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/otp")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class OtpController {

    private static final Logger logger =
            LoggerFactory.getLogger(OtpController.class);

    private final EmailOtpService emailOtpService;
    private final OtpVerificationRepository otpRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    public OtpController(
            EmailOtpService emailOtpService,
            OtpVerificationRepository otpRepository,
            UserRepository userRepository,
            UserService userService) {

        this.emailOtpService = emailOtpService;
        this.otpRepository = otpRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    // =====================================================
    // 1. REGISTRATION - SEND OTP
    // =====================================================

    @PostMapping("/registration/send")
    public ResponseEntity<Map<String, String>> sendRegistrationOtp(
            @RequestBody Map<String, String> request) {

        String name = request.get("name");
        String email = request.get("email");
        String password = request.get("password");

        if (name == null || name.isBlank()
                || email == null || email.isBlank()
                || password == null || password.length() < 8) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter your name, valid email and password of at least 8 characters"
            );
        }

        email = normalizeEmail(email);

        if (!isValidEmail(email)) {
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

        String passwordHash = passwordEncoder.encode(password);

        emailOtpService.sendOtp(
                email,
                "REGISTRATION",
                name.trim(),
                passwordHash
        );

        Map<String, String> response = new LinkedHashMap<>();

        response.put(
                "message",
                "Registration OTP sent successfully"
        );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // 2. REGISTRATION - VERIFY OTP AND CREATE ACCOUNT
    // =====================================================

    @PostMapping("/registration/verify")
    public ResponseEntity<Map<String, Object>> verifyRegistrationOtp(
            @RequestBody Map<String, String> request) {

        String email = request.get("email");
        String otp = request.get("otp");

        if (email == null || email.isBlank()
                || otp == null || otp.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email and OTP are required"
            );
        }

        email = normalizeEmail(email);

        emailOtpService.verifyOtp(
                email,
                "REGISTRATION",
                otp
        );

        OtpVerification verification = otpRepository
                .findTopByIdentifierAndPurposeOrderByCreatedAtDesc(
                        email,
                        "REGISTRATION"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Registration verification record not found"
                ));

        if (!verification.isVerified()
                || verification.getPendingName() == null
                || verification.getPendingPasswordHash() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Registration verification is incomplete"
            );
        }

        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email is already registered"
            );
        }

        User user = new User();

        user.setName(verification.getPendingName());
        user.setEmail(email);

        // Already BCrypt encrypted during registration.
        user.setPassword(
                verification.getPendingPasswordHash()
        );

        user.setEmailVerified(true);

        User savedUser = userRepository.save(user);

        otpRepository.delete(verification);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put(
                "message",
                "Registration completed successfully"
        );

        response.put("id", savedUser.getId());
        response.put("name", savedUser.getName());
        response.put("email", savedUser.getEmail());

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // 3. LOGIN - VERIFY PASSWORD AND SEND OTP
    // =====================================================

    @PostMapping("/login/send")
    public ResponseEntity<Map<String, String>> sendLoginOtp(
            @RequestBody Map<String, String> request) {

        String identifier = request.get("identifier");
        String password = request.get("password");

        if (identifier == null || identifier.isBlank()
                || password == null || password.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email/mobile number and password are required"
            );
        }

        User user = userService.loginUser(
                identifier.trim(),
                password
        );

        if (user.getEmail() == null
                || user.getEmail().isBlank()
                || !user.isEmailVerified()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A verified email address is required for OTP login"
            );
        }

        String email = normalizeEmail(user.getEmail());

        emailOtpService.sendOtp(
                email,
                "LOGIN",
                null,
                null
        );

        Map<String, String> response = new LinkedHashMap<>();

        response.put(
                "message",
                "Login OTP sent successfully"
        );

        response.put(
                "maskedEmail",
                maskEmail(email)
        );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // 4. LOGIN - VERIFY OTP AND CREATE SESSION
    // =====================================================

    @PostMapping("/login/verify")
    public ResponseEntity<Map<String, Object>> verifyLoginOtp(
            @RequestBody Map<String, String> request,
            HttpServletRequest servletRequest) {

        String email = request.get("email");
        String otp = request.get("otp");

        if (email == null || email.isBlank()
                || otp == null || otp.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email and OTP are required"
            );
        }

        email = normalizeEmail(email);

        emailOtpService.verifyOtp(
                email,
                "LOGIN",
                otp
        );

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User account not found"
                ));

        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Email verification is required"
            );
        }

        HttpSession session =
                servletRequest.getSession(true);

        servletRequest.changeSessionId();

        session.setAttribute("USER_ID", user.getId());
        session.setAttribute("USER_EMAIL", user.getEmail());

        otpRepository
                .findTopByIdentifierAndPurposeOrderByCreatedAtDesc(
                        email,
                        "LOGIN"
                )
                .ifPresent(otpRepository::delete);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Login successful");
        response.put("id", user.getId());
        response.put("name", user.getName());
        response.put("email", user.getEmail());

        return ResponseEntity.ok(response);
    }

    // =====================================================
    // 5. FORGOT PASSWORD - SEND OTP
    // =====================================================

    @PostMapping("/password-reset/send")
    public ResponseEntity<Map<String, String>> sendPasswordResetOtp(
            @RequestBody Map<String, String> request) {

        String email = request.get("email");

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email address is required"
            );
        }

        email = normalizeEmail(email);

        if (!isValidEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a valid email address"
            );
        }

        /*
         * Do not reveal whether an email is registered.
         * Send OTP only to an existing verified account.
         */

        User user = userRepository.findByEmail(email)
                .orElse(null);

        if (user != null
                && user.isEmailVerified()) {

            try {

                emailOtpService.sendOtp(
                        email,
                        "PASSWORD_RESET",
                        null,
                        null
                );

            } catch (ResponseStatusException exception) {

                // Keep the response generic to avoid
                // revealing account existence.
                logger.warn(
                        "Password reset OTP request could not be completed."
                );
            }
        }

        Map<String, String> response = new LinkedHashMap<>();

        response.put(
                "message",
                "If an eligible account exists, a password reset OTP has been sent to its registered email address."
        );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // 6. FORGOT PASSWORD - VERIFY OTP
    // =====================================================

    @PostMapping("/password-reset/verify")
    public ResponseEntity<Map<String, String>> verifyPasswordResetOtp(
            @RequestBody Map<String, String> request) {

        String email = request.get("email");
        String otp = request.get("otp");

        if (email == null || email.isBlank()
                || otp == null || otp.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email and OTP are required"
            );
        }

        email = normalizeEmail(email);

        emailOtpService.verifyOtp(
                email,
                "PASSWORD_RESET",
                otp
        );

        Map<String, String> response = new LinkedHashMap<>();

        response.put(
                "message",
                "OTP verified successfully. You can now create a new password."
        );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // 7. FORGOT PASSWORD - SET NEW PASSWORD
    // =====================================================

    @PostMapping("/password-reset/complete")
    @Transactional
    public ResponseEntity<Map<String, String>> completePasswordReset(
            @RequestBody Map<String, String> request) {

        String email = request.get("email");
        String newPassword = request.get("newPassword");
        String confirmPassword = request.get("confirmPassword");

        if (email == null || email.isBlank()
                || newPassword == null
                || confirmPassword == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email and both password fields are required"
            );
        }

        email = normalizeEmail(email);

        if (!isValidEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a valid email address"
            );
        }

        if (newPassword.length() < 8) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must contain at least 8 characters"
            );
        }

        if (!newPassword.equals(confirmPassword)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password and confirm password do not match"
            );
        }

        /*
         * Check that the latest PASSWORD_RESET OTP
         * was successfully verified and has not expired.
         */

        OtpVerification verification = otpRepository
                .findTopByIdentifierAndPurposeOrderByCreatedAtDesc(
                        email,
                        "PASSWORD_RESET"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Please verify your password reset OTP first"
                ));

        if (!verification.isVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OTP verification is required before resetting the password"
            );
        }

        if (verification.getExpiresAt() == null
                || !LocalDateTime.now().isBefore(
                        verification.getExpiresAt())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password reset OTP has expired. Request a new OTP."
            );
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Password reset request is invalid"
                ));

        if (!user.isEmailVerified()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Verified email address is required"
            );
        }

        // Encrypt the new password using BCrypt.
        String newPasswordHash =
                passwordEncoder.encode(newPassword);

        user.setPassword(newPasswordHash);

        userRepository.save(user);

        // Consume the verified OTP so it cannot be reused.
        otpRepository.delete(verification);

        Map<String, String> response = new LinkedHashMap<>();

        response.put(
                "message",
                "Password reset successfully. Please sign in using your new password."
        );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // 8. HELPER - NORMALIZE EMAIL
    // =====================================================

    private String normalizeEmail(String email) {

        return email.trim().toLowerCase(Locale.ROOT);
    }


    // =====================================================
    // 9. HELPER - VALIDATE EMAIL
    // =====================================================

    private boolean isValidEmail(String email) {

        return email.matches(
                "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
        );
    }


    // =====================================================
    // 10. HELPER - MASK EMAIL
    // =====================================================

    private String maskEmail(String email) {

        String[] parts = email.split("@", 2);

        if (parts.length != 2) {
            return "your registered email";
        }

        String username = parts[0];

        if (username.length() <= 2) {
            return username.charAt(0)
                    + "***@"
                    + parts[1];
        }

        return username.substring(0, 2)
                + "***@"
                + parts[1];
    }
    @PostMapping("/session/unlock")
public ResponseEntity<Map<String, String>> unlockSession(
        @RequestBody Map<String, String> request,
        HttpServletRequest servletRequest) {

    HttpSession session = servletRequest.getSession(false);

    if (session == null) {
        throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Session expired. Please log in again."
        );
    }

    String email = (String) session.getAttribute("USER_EMAIL");
    String password = request.get("password");

    if (email == null || password == null || password.isBlank()) {
        throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid session or password."
        );
    }

    User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User not found."
            ));

    if (!passwordEncoder.matches(password, user.getPassword())) {
        throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Incorrect password."
        );
    }

    Map<String, String> response = new LinkedHashMap<>();
    response.put("message", "Session unlocked successfully.");

    return ResponseEntity.ok(response);
}
}