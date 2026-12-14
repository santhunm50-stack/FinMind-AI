package com.finmind.finmind.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.finmind.finmind.entity.OtpVerification;

public interface OtpVerificationRepository
        extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification> findTopByIdentifierAndPurposeOrderByCreatedAtDesc(
            String identifier,
            String purpose
    );

    @Modifying
    @Query("DELETE FROM OtpVerification o WHERE o.identifier = :identifier AND o.purpose = :purpose")
    int deleteByIdentifierAndPurpose(
            @Param("identifier") String identifier,
            @Param("purpose") String purpose
    );
}