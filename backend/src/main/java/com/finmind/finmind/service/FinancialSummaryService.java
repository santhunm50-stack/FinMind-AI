package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.repository.TransactionRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
public class FinancialSummaryService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public FinancialSummaryService(
            TransactionRepository transactionRepository,
            UserRepository userRepository) {

        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    public Map<String, Object> getFinancialSummary(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            );
        }

        BigDecimal totalIncome =
                transactionRepository.getTotalByUserAndType(
                        userId, "INCOME"
                );

        BigDecimal totalExpenses =
                transactionRepository.getTotalByUserAndType(
                        userId, "EXPENSE"
                );

        BigDecimal balance = totalIncome.subtract(totalExpenses);

        return Map.of(
                "userId", userId,
                "totalIncome", totalIncome,
                "totalExpenses", totalExpenses,
                "balance", balance
        );
    }
}