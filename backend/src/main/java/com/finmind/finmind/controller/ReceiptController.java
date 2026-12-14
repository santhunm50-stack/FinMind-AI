package com.finmind.finmind.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.finmind.finmind.entity.ReceiptImage;
import com.finmind.finmind.service.ReceiptService;
import com.finmind.finmind.service.ReceiptStorageService;

@RestController
@RequestMapping("/api/receipts")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class ReceiptController {

    private final ReceiptService receiptService;
    private final ReceiptStorageService storageService;

    public ReceiptController(
            ReceiptService receiptService,
            ReceiptStorageService storageService) {

        this.receiptService = receiptService;
        this.storageService = storageService;
    }

    // --------------------------------------------
    // 1. SCAN RECEIPT USING OCR
    // --------------------------------------------

    @PostMapping(
            value = "/scan",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> scanReceipt(
            @RequestParam("file") MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload a receipt image."
            );
        }

        return receiptService.scanReceipt(file);
    }

    // --------------------------------------------
    // 2. SAVE VERIFIED EXPENSE AND IMAGE IN MYSQL
    // --------------------------------------------

    @PostMapping(
            value = "/confirm",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public Map<String, Object> confirmReceipt(

            @RequestParam Long userId,

            @RequestParam BigDecimal amount,

            @RequestParam String merchant,

            @RequestParam String category,

            @RequestParam(required = false) String date,

            @RequestParam(required = false) String receiptNo,

            @RequestParam(required = false) BigDecimal subtotal,

            @RequestParam(required = false) BigDecimal tax,

            @RequestParam(required = false) BigDecimal discount,

            @RequestParam("file") MultipartFile file
    ) throws Exception {

        // Validate user ID
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user ID."
            );
        }

        // Validate amount
        if (amount == null ||
                amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Please enter a valid receipt amount."
            );
        }

        // Validate merchant
        if (merchant == null || merchant.isBlank()) {
            throw new IllegalArgumentException(
                    "Merchant name is required."
            );
        }

        // Validate category
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException(
                    "Expense category is required."
            );
        }

        // Validate receipt image
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please upload the original receipt image."
            );
        }

        // Validate image format
        String contentType = file.getContentType();

        if (contentType == null ||
                !contentType.startsWith("image/")) {

            throw new IllegalArgumentException(
                    "Only receipt image files are allowed."
            );
        }

        // Validate image size: maximum 5 MB
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException(
                    "Receipt image must be smaller than 5 MB."
            );
        }

        // Safely handle missing date
        LocalDate transactionDate;

        if (date == null ||
                date.isBlank() ||
                date.equalsIgnoreCase("Date not detected") ||
                date.equalsIgnoreCase("null")) {

            transactionDate = LocalDate.now();

        } else {

            try {
                transactionDate = LocalDate.parse(date);

            } catch (Exception e) {

                throw new IllegalArgumentException(
                        "Invalid receipt date. Please verify the date."
                );
            }
        }

        // Save transaction and original receipt image
        return storageService.saveReceipt(
                userId,
                amount,
                merchant.trim(),
                category.trim(),
                transactionDate,
                receiptNo,
                subtotal,
                tax,
                discount,
                file
        );
    }

    // --------------------------------------------
    // 3. GET RECEIPT HISTORY
    // --------------------------------------------

    @GetMapping("/history/{userId}")
    public List<Map<String, Object>> getHistory(
            @PathVariable Long userId) {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException(
                    "Invalid user ID."
            );
        }

        return storageService.getHistory(userId);
    }

    // --------------------------------------------
    // 4. VIEW ORIGINAL RECEIPT IMAGE
    // --------------------------------------------

    @GetMapping("/{transactionId}/image")
    public ResponseEntity<byte[]> getReceiptImage(

            @PathVariable Long transactionId,

            @RequestParam Long userId) {

        if (transactionId == null || transactionId <= 0 ||
                userId == null || userId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid transaction or user ID."
            );
        }

        ReceiptImage image =
                storageService.getReceiptImage(
                        transactionId,
                        userId
                );

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(
                                image.getContentType()
                        )
                )
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" +
                                image.getFileName()
                                        .replace("\"", "") +
                                "\""
                )
                .body(image.getImageData());
    }
}