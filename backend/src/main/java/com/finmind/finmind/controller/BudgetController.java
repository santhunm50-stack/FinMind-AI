package com.finmind.finmind.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.entity.Budget;
import com.finmind.finmind.service.BudgetService;

@RestController
@RequestMapping("/api/budgets")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)

public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    // Create a Monthly Budget
    @PostMapping("/create")
    public Map<String, Object> createBudget(
            @RequestBody Map<String, String> request) {

        Long userId = Long.parseLong(request.get("userId"));
        String category = request.get("category");
        BigDecimal amountLimit =
                new BigDecimal(request.get("amountLimit"));
        int month = Integer.parseInt(request.get("month"));
        int year = Integer.parseInt(request.get("year"));

        Budget budget = budgetService.createBudget(
                userId, category, amountLimit, month, year);

        return Map.of(
                "message", "Budget created successfully!",
                "id", budget.getId(),
                "category", budget.getCategory(),
                "amountLimit", budget.getAmountLimit(),
                "month", budget.getMonth(),
                "year", budget.getYear()
        );
    }

    // Get Monthly Budgets and Spending Details
    @GetMapping("/user/{userId}")
    public List<Map<String, Object>> getBudgets(
            @PathVariable Long userId,
            @RequestParam int month,
            @RequestParam int year) {

        return budgetService.getBudgets(userId, month, year);
    }
}