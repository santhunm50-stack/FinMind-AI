package com.finmind.finmind.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finmind.finmind.entity.OtpVerification;
import com.finmind.finmind.repository.OtpVerificationRepository;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Service
public class EmailOtpService {

    private final OtpVerificationRepository otpRepository;

    @Value("${RESEND_API_KEY:}")
    private String resendApiKey;

    @Value("${RESEND_FROM_EMAIL:onboarding@resend.dev}")
    private String senderEmail;

    private final SecureRandom secureRandom = new SecureRandom();

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private static final int OTP_RESEND_COOLDOWN_SECONDS = 60;
    private static final int OTP_VALIDITY_MINUTES = 5;
    private static final int MAX_OTP_ATTEMPTS = 5;

    public EmailOtpService(
            OtpVerificationRepository otpRepository) {

        this.otpRepository = otpRepository;
    }

    // ==========================================
    // GENERATE AND SEND OTP
    // ==========================================

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void sendOtp(
            String email,
            String purpose,
            String pendingName,
            String pendingPasswordHash) {

        if (email == null || email.trim().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email address is required."
            );
        }

        final String recipientEmail =
                email.trim().toLowerCase(Locale.ROOT);

        if (!recipientEmail.matches(
                "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enter a valid email address."
            );
        }

        if (purpose == null ||
                (!purpose.equals("REGISTRATION")
                && !purpose.equals("LOGIN")
                && !purpose.equals("PASSWORD_RESET"))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid OTP purpose."
            );
        }

        if (resendApiKey == null || resendApiKey.trim().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Resend API key is not configured."
            );
        }

        // Check resend cooldown

        otpRepository
                .findTopByIdentifierAndPurposeOrderByCreatedAtDesc(
                        recipientEmail, purpose)
                .ifPresent(existing -> {

                    if (existing.getCreatedAt().isAfter(
                            LocalDateTime.now().minusSeconds(
                                    OTP_RESEND_COOLDOWN_SECONDS))) {

                        throw new ResponseStatusException(
                                HttpStatus.TOO_MANY_REQUESTS,
                                "Please wait 60 seconds before requesting another OTP."
                        );
                    }
                });

        // Generate six-digit OTP

        String otp = String.format(
                "%06d",
                secureRandom.nextInt(1_000_000)
        );

        OtpVerification verification = new OtpVerification();

        verification.setIdentifier(recipientEmail);
        verification.setPurpose(purpose);

        verification.setOtpHash(
                passwordEncoder.encode(otp)
        );

        verification.setExpiresAt(
                LocalDateTime.now().plusMinutes(OTP_VALIDITY_MINUTES)
        );

        verification.setAttempts(0);
        verification.setVerified(false);

        verification.setPendingName(pendingName);
        verification.setPendingPasswordHash(pendingPasswordHash);

        // Delete previous OTP and save new OTP

        otpRepository.deleteByIdentifierAndPurpose(
                recipientEmail, purpose
        );

        otpRepository.save(verification);

        // ==========================================
        // SEND OTP USING RESEND API
        // ==========================================

        try {

            String subject = "FinMind AI - Email Verification";

            String emailText =
                    "Hello,\n\n"
                    + "Your FinMind AI verification code is:\n\n"
                    + otp
                    + "\n\nThis OTP is valid for 5 minutes.\n"
                    + "You can request another OTP after 60 seconds.\n\n"
                    + "Do not share this code with anyone.\n\n"
                    + "Regards,\n"
                    + "FinMind AI Team";

            Map<String, Object> emailData = new HashMap<>();

            emailData.put("from", senderEmail);
            emailData.put("to", new String[]{recipientEmail});
            emailData.put("subject", subject);
            emailData.put("text", emailText);

            String jsonBody =
                    objectMapper.writeValueAsString(emailData);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            jsonBody,
                            StandardCharsets.UTF_8
                    ))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() != 200
                    && response.statusCode() != 201) {

                System.err.println(
                        "FINMIND RESEND ERROR. HTTP STATUS: "
                                + response.statusCode()
                );

                System.err.println(
                        "RESEND RESPONSE: " + response.body()
                );

                otpRepository.delete(verification);

                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Unable to send verification email. Please try again later."
                );
            }

            System.out.println(
                    "FINMIND: OTP EMAIL SENT SUCCESSFULLY THROUGH RESEND."
            );

        } catch (ResponseStatusException exception) {

            throw exception;

        } catch (Exception exception) {

            otpRepository.delete(verification);

            System.err.println("FINMIND RESEND CONNECTION ERROR:");
            exception.printStackTrace();

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to send verification email. Please try again later."
            );
        }
    }

    // ==========================================
    // VERIFY OTP
    // ==========================================

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void verifyOtp(
            String email,
            String purpose,
            String submittedOtp) {

        if (email == null || email.trim().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Email address is required."
            );
        }

        final String recipientEmail =
                email.trim().toLowerCase(Locale.ROOT);

        OtpVerification verification = otpRepository
                .findTopByIdentifierAndPurposeOrderByCreatedAtDesc(
                        recipientEmail, purpose)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "OTP not found. Please request a new OTP."
                ));

        // Check whether OTP is already verified

        if (verification.isVerified()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OTP has already been verified."
            );
        }

        // Check OTP expiry

        if (LocalDateTime.now().isAfter(
                verification.getExpiresAt())) {

            otpRepository.delete(verification);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "OTP has expired. Please request a new OTP."
            );
        }

        // Maximum five incorrect attempts

        if (verification.getAttempts() >= MAX_OTP_ATTEMPTS) {

            otpRepository.delete(verification);

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Maximum OTP attempts reached. Request a new OTP."
            );
        }

        // Validate submitted OTP

        if (submittedOtp == null
                || !submittedOtp.matches("\\d{6}")
                || !passwordEncoder.matches(
                        submittedOtp,
                        verification.getOtpHash())) {

            verification.setAttempts(
                    verification.getAttempts() + 1
            );

            if (verification.getAttempts() >= MAX_OTP_ATTEMPTS) {

                otpRepository.delete(verification);

                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Five incorrect attempts reached. This OTP is no longer valid."
                );
            }

            otpRepository.save(verification);

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Incorrect OTP. You have "
                            + (MAX_OTP_ATTEMPTS - verification.getAttempts())
                            + " attempt(s) remaining."
            );
        }

        // OTP verified successfully

        verification.setVerified(true);

        otpRepository.save(verification);

        System.out.println("FINMIND: OTP VERIFIED SUCCESSFULLY.");
    }
}