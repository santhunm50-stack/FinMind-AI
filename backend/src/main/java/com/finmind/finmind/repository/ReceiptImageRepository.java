package com.finmind.finmind.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.finmind.finmind.entity.ReceiptImage;

public interface ReceiptImageRepository
        extends JpaRepository<ReceiptImage, Long> {

    List<ReceiptImage> findByUser_IdOrderByUploadedAtDesc(Long userId);

    Optional<ReceiptImage> findByTransaction_IdAndUser_Id(
            Long transactionId,
            Long userId
    );

    Optional<ReceiptImage> findByTransaction_Id(Long transactionId);
}