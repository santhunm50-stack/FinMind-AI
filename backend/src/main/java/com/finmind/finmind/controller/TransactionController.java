package com.finmind.finmind.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.entity.Transaction;
import com.finmind.finmind.service.TransactionService;

@RestController
@RequestMapping("/api/transactions")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    // Convert transaction into API response
    private Map<String, Object> transactionResponse(Transaction transaction) {

        Map<String, Object> response = new HashMap<>();

        response.put("id", transaction.getId());
        response.put("amount", transaction.getAmount());
        response.put("type", transaction.getType());
        response.put("category", transaction.getCategory());
        response.put("description",
                transaction.getDescription() != null
                        ? transaction.getDescription() : "");
        response.put("paymentMethod",
                transaction.getPaymentMethod() != null
                        ? transaction.getPaymentMethod() : "Not specified");
        response.put("date", transaction.getTransactionDate());

        return response;
    }

    // Add new income or expense
    @PostMapping("/add")
    public Map<String, Object> addTransaction(
            @RequestBody Map<String, String> request) {

        Long userId = Long.parseLong(request.get("userId"));

        BigDecimal amount = new BigDecimal(request.get("amount"));

        String type = request.get("type");
        String category = request.get("category");
        String description = request.get("description");
        String paymentMethod = request.get("paymentMethod");

        LocalDate transactionDate =
                request.get("transactionDate") != null
                        ? LocalDate.parse(request.get("transactionDate"))
                        : LocalDate.now();

        Transaction savedTransaction =
                transactionService.addTransaction(
                        userId,
                        amount,
                        type,
                        category,
                        description,
                        paymentMethod,
                        transactionDate
                );

        Map<String, Object> response =
                transactionResponse(savedTransaction);

        response.put("message", "Transaction added successfully!");

        return response;
    }

    // Get all transactions for a user
    @GetMapping("/user/{userId}")
    public List<Map<String, Object>> getTransactions(
            @PathVariable Long userId) {

        return transactionService.getTransactions(userId)
                .stream()
                .map(this::transactionResponse)
                .toList();
    }

    // Update existing transaction
    @PutMapping("/update/{transactionId}")
    public Map<String, Object> updateTransaction(
            @PathVariable Long transactionId,
            @RequestBody Map<String, String> request) {

        Long userId = Long.parseLong(request.get("userId"));

        BigDecimal amount = new BigDecimal(request.get("amount"));

        String type = request.get("type");
        String category = request.get("category");
        String description = request.get("description");
        String paymentMethod = request.get("paymentMethod");

        LocalDate transactionDate =
                request.get("transactionDate") != null
                        ? LocalDate.parse(request.get("transactionDate"))
                        : LocalDate.now();

        Transaction updatedTransaction =
                transactionService.updateTransaction(
                        transactionId,
                        userId,
                        amount,
                        type,
                        category,
                        description,
                        paymentMethod,
                        transactionDate
                );

        Map<String, Object> response =
                transactionResponse(updatedTransaction);

        response.put("message", "Transaction updated successfully!");

        return response;
    }

    // Delete existing transaction
    @DeleteMapping("/delete/{transactionId}")
    public Map<String, String> deleteTransaction(
            @PathVariable Long transactionId,
            @RequestParam Long userId) {

        transactionService.deleteTransaction(transactionId, userId);

        return Map.of(
                "message",
                "Transaction deleted successfully!"
        );
    }
}