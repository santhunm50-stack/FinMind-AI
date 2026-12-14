package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.Transaction;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.TransactionRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public TransactionService(
            TransactionRepository transactionRepository,
            UserRepository userRepository) {

        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    // Validate transaction details
    private void validateTransaction(
            BigDecimal amount,
            String type,
            String category) {

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Amount must be greater than zero"
            );
        }

        if (type == null ||
                (!"INCOME".equalsIgnoreCase(type)
                && !"EXPENSE".equalsIgnoreCase(type))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid transaction type"
            );
        }

        if (category == null || category.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Category is required"
            );
        }
    }

    // Add income or expense
    public Transaction addTransaction(
            Long userId,
            BigDecimal amount,
            String type,
            String category,
            String description,
            String paymentMethod,
            LocalDate transactionDate) {

        validateTransaction(amount, type, category);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        Transaction transaction = new Transaction();

        transaction.setUser(user);
        transaction.setAmount(amount);
        transaction.setType(type.toUpperCase());
        transaction.setCategory(category);
        transaction.setDescription(description);

        transaction.setPaymentMethod(
                paymentMethod != null && !paymentMethod.isBlank()
                        ? paymentMethod
                        : "Not specified"
        );

        transaction.setTransactionDate(
                transactionDate != null
                        ? transactionDate
                        : LocalDate.now()
        );

        return transactionRepository.save(transaction);
    }

    // Get all transactions belonging to a user
    public List<Transaction> getTransactions(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            );
        }

        return transactionRepository.findByUserId(userId);
    }

    // Update an existing transaction
    @Transactional
    public Transaction updateTransaction(
            Long transactionId,
            Long userId,
            BigDecimal amount,
            String type,
            String category,
            String description,
            String paymentMethod,
            LocalDate transactionDate) {

        validateTransaction(amount, type, category);

        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Transaction not found"
                ));

        // Ensure the transaction belongs to this user
        if (!transaction.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot modify this transaction"
            );
        }

        transaction.setAmount(amount);
        transaction.setType(type.toUpperCase());
        transaction.setCategory(category);
        transaction.setDescription(description);

        transaction.setPaymentMethod(
                paymentMethod != null && !paymentMethod.isBlank()
                        ? paymentMethod
                        : "Not specified"
        );

        transaction.setTransactionDate(
                transactionDate != null
                        ? transactionDate
                        : LocalDate.now()
        );

        return transactionRepository.save(transaction);
    }

    // Delete an existing transaction
    @Transactional
    public void deleteTransaction(Long transactionId, Long userId) {

        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Transaction not found"
                ));

        // Ensure the transaction belongs to this user
        if (!transaction.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot delete this transaction"
            );
        }

        transactionRepository.delete(transaction);
    }

    // Save scanned receipt as an expense
    public Transaction saveReceiptExpense(
            Long userId,
            BigDecimal amount,
            String merchant,
            String category,
            LocalDate transactionDate) {

        if (merchant == null || merchant.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Merchant name is required"
            );
        }

        return addTransaction(
                userId,
                amount,
                "EXPENSE",
                category,
                "Receipt purchase: " + merchant,
                "Not specified",
                transactionDate
        );
    }
}