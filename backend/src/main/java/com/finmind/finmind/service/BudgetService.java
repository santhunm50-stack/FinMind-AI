package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.Budget;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.BudgetRepository;
import com.finmind.finmind.repository.TransactionRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public BudgetService(
            BudgetRepository budgetRepository,
            TransactionRepository transactionRepository,
            UserRepository userRepository) {

        this.budgetRepository = budgetRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    // Create Monthly Category Budget
    public Budget createBudget(
            Long userId,
            String category,
            BigDecimal amountLimit,
            int month,
            int year) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        if (category == null || category.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Category is required");
        }

        if (amountLimit == null ||
                amountLimit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Budget amount must be greater than zero");
        }

        if (month < 1 || month > 12 || year < 2000 || year > 9999) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid month or year");
        }

        if (budgetRepository.findByUserIdAndCategoryAndMonthAndYear(
                userId, category.trim(), month, year).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Budget already exists for this category and month");
        }

        Budget budget = new Budget();
        budget.setUser(user);
        budget.setCategory(category.trim());
        budget.setAmountLimit(amountLimit);
        budget.setMonth(month);
        budget.setYear(year);

        return budgetRepository.save(budget);
    }

    // Get Budgets with Spending Details
    public List<Map<String, Object>> getBudgets(
            Long userId, int month, int year) {

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "User not found");
        }

        if (month < 1 || month > 12 || year < 2000 || year > 9999) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid month or year");
        }

        return budgetRepository.findByUserId(userId)
                .stream()
                .filter(b -> b.getMonth() == month && b.getYear() == year)
                .map(budget -> {

                    BigDecimal spent =
                            transactionRepository.getCategoryExpenseTotal(
                                    userId,
                                    budget.getCategory(),
                                    YearMonth.of(year, month).atDay(1),
                                    YearMonth.of(year, month).atEndOfMonth()
                            );

                    BigDecimal remaining =
                            budget.getAmountLimit().subtract(spent);

                    String status = spent.compareTo(budget.getAmountLimit()) > 0
                            ? "EXCEEDED"
                            : spent.compareTo(budget.getAmountLimit()) == 0
                            ? "LIMIT_REACHED"
                            : "WITHIN_LIMIT";

                    return Map.<String, Object>of(
                            "id", budget.getId(),
                            "category", budget.getCategory(),
                            "month", month,
                            "year", year,
                            "budgetLimit", budget.getAmountLimit(),
                            "spent", spent,
                            "remaining", remaining,
                            "status", status
                    );
                })
                .toList();
    }
}