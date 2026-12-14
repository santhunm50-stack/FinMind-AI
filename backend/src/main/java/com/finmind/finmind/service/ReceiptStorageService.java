package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.ReceiptImage;
import com.finmind.finmind.entity.Transaction;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.ReceiptImageRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
public class ReceiptStorageService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;

    private static final List<String> ALLOWED_TYPES = List.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    private final ReceiptImageRepository receiptRepository;
    private final UserRepository userRepository;
    private final TransactionService transactionService;

    public ReceiptStorageService(
            ReceiptImageRepository receiptRepository,
            UserRepository userRepository,
            TransactionService transactionService) {

        this.receiptRepository = receiptRepository;
        this.userRepository = userRepository;
        this.transactionService = transactionService;
    }

    // --------------------------------------------------
    // SAVE RECEIPT IMAGE AND EXPENSE
    // --------------------------------------------------

    @Transactional
    public Map<String, Object> saveReceipt(
            Long userId,
            BigDecimal amount,
            String merchant,
            String category,
            LocalDate date,
            String receiptNo,
            BigDecimal subtotal,
            BigDecimal tax,
            BigDecimal discount,
            MultipartFile file) throws Exception {

        // Validate user
        if (userId == null || userId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid user ID."
            );
        }

        // Validate amount
        if (amount == null ||
                amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter a valid receipt amount."
            );
        }

        // Validate merchant
        if (merchant == null || merchant.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Merchant name is required."
            );
        }

        // Validate category
        if (category == null || category.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Expense category is required."
            );
        }

        // Validate date
        if (date == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Receipt date is required."
            );
        }

        // Validate image
        validateReceiptFile(file);

        // Find user
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found."
                ));

        // Create transaction
        Transaction transaction =
                transactionService.saveReceiptExpense(
                        userId,
                        amount,
                        merchant.trim(),
                        category.trim(),
                        date
                );

        // Create receipt image entity
        ReceiptImage image = new ReceiptImage();

        image.setUser(user);
        image.setTransaction(transaction);

        image.setFileName(
                sanitizeFileName(file.getOriginalFilename())
        );

        image.setContentType(file.getContentType());
        image.setImageData(file.getBytes());

        // Save additional receipt details
        image.setReceiptNo(
                receiptNo == null ? null : receiptNo.trim()
        );

        image.setSubtotal(subtotal);
        image.setTax(tax);
        image.setDiscount(discount);

        image.setUploadedAt(LocalDateTime.now());

        // Store image and metadata in MySQL
        ReceiptImage savedImage =
                receiptRepository.save(image);

        // Return response
        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put(
                "message",
                "Receipt and expense saved successfully!"
        );

        response.put("transactionId", transaction.getId());
        response.put("receiptId", savedImage.getId());
        response.put("userId", userId);
        response.put("merchant", merchant.trim());
        response.put("amount", transaction.getAmount());
        response.put("category", transaction.getCategory());
        response.put("type", "EXPENSE");
        response.put("date", transaction.getTransactionDate());
        response.put("receiptNo", savedImage.getReceiptNo());

        return response;
    }

    // --------------------------------------------------
    // VALIDATE RECEIPT IMAGE
    // --------------------------------------------------

    private void validateReceiptFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Receipt image is required."
            );
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Receipt image must be smaller than 5 MB."
            );
        }

        String contentType = file.getContentType();

        if (contentType == null ||
                !ALLOWED_TYPES.contains(
                        contentType.toLowerCase()
                )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only JPG, PNG and WEBP images are supported."
            );
        }
    }

    // --------------------------------------------------
    // SANITIZE FILE NAME
    // --------------------------------------------------

    private String sanitizeFileName(String fileName) {

        if (fileName == null || fileName.isBlank()) {
            return "receipt-image";
        }

        String sanitized = fileName
                .replace("\\", "/");

        sanitized = sanitized.substring(
                sanitized.lastIndexOf("/") + 1
        );

        sanitized = sanitized.replaceAll(
                "[^a-zA-Z0-9._-]",
                "_"
        );

        return sanitized.length() > 255
                ? sanitized.substring(0, 255)
                : sanitized;
    }

    // --------------------------------------------------
    // GET RECEIPT HISTORY
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getHistory(Long userId) {

        if (userId == null || userId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid user ID."
            );
        }

        return receiptRepository
                .findByUser_IdOrderByUploadedAtDesc(userId)
                .stream()
                .map(image -> {

                    Transaction transaction =
                            image.getTransaction();

                    Map<String, Object> item =
                            new LinkedHashMap<>();

                    String merchant =
                            transaction.getDescription();

                    // Remove automatic receipt description prefix
                    if (merchant != null &&
                            merchant.startsWith("Receipt purchase: ")) {

                        merchant = merchant.substring(
                                "Receipt purchase: ".length()
                        );
                    }

                    item.put(
                            "id",
                            String.valueOf(image.getId())
                    );

                    item.put(
                            "transactionId",
                            transaction.getId()
                    );

                    item.put("merchant", merchant);
                    item.put(
                            "category",
                            transaction.getCategory()
                    );

                    item.put(
                            "amount",
                            transaction.getAmount()
                    );

                    item.put(
                            "date",
                            transaction.getTransactionDate()
                    );

                    item.put(
                            "receiptNo",
                            image.getReceiptNo()
                    );

                    item.put(
                            "subtotal",
                            image.getSubtotal()
                    );

                    item.put(
                            "tax",
                            image.getTax()
                    );

                    item.put(
                            "discount",
                            image.getDiscount()
                    );

                    item.put(
                            "uploadedAt",
                            image.getUploadedAt()
                    );

                    item.put("hasImage", true);

                    return item;
                })
                .toList();
    }

    // --------------------------------------------------
    // GET ORIGINAL RECEIPT IMAGE
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public ReceiptImage getReceiptImage(
            Long transactionId,
            Long userId) {

        if (transactionId == null || transactionId <= 0 ||
                userId == null || userId <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid transaction or user ID."
            );
        }

        return receiptRepository
                .findByTransaction_IdAndUser_Id(
                        transactionId,
                        userId
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Receipt image not found."
                ));
    }
}