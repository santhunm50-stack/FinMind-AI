package com.finmind.finmind.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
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

import com.finmind.finmind.entity.SavingsGoal;
import com.finmind.finmind.service.SavingsGoalService;

@RestController
@RequestMapping("/api/savings-goals")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class SavingsGoalController {

    private final SavingsGoalService goalService;

    public SavingsGoalController(SavingsGoalService goalService) {
        this.goalService = goalService;
    }

    // Create Goal
    @PostMapping("/create")
    public Map<String, Object> createGoal(
            @RequestBody Map<String, Object> request) {

        Long userId = Long.valueOf(request.get("userId").toString());

        String name = request.get("name").toString();

        BigDecimal targetAmount =
                new BigDecimal(request.get("targetAmount").toString());

        BigDecimal savedAmount =
                request.get("savedAmount") == null
                ? BigDecimal.ZERO
                : new BigDecimal(request.get("savedAmount").toString());

        LocalDate deadline =
                request.get("deadline") == null ||
                request.get("deadline").toString().isBlank()
                ? null
                : LocalDate.parse(request.get("deadline").toString());

        SavingsGoal goal = goalService.createGoal(
                userId, name, targetAmount, savedAmount, deadline);

        return convertGoal(goal);
    }

    // Get All Goals
    @GetMapping("/user/{userId}")
    public List<Map<String, Object>> getGoals(
            @PathVariable Long userId) {

        return goalService.getGoals(userId)
                .stream()
                .map(this::convertGoal)
                .toList();
    }

    // Update Goal
    @PutMapping("/update/{goalId}")
    public Map<String, Object> updateGoal(
            @PathVariable Long goalId,
            @RequestBody Map<String, Object> request) {

        Long userId = Long.valueOf(request.get("userId").toString());

        String name = request.get("name").toString();

        BigDecimal targetAmount =
                new BigDecimal(request.get("targetAmount").toString());

        BigDecimal savedAmount =
                new BigDecimal(request.get("savedAmount").toString());

        LocalDate deadline =
                request.get("deadline") == null ||
                request.get("deadline").toString().isBlank()
                ? null
                : LocalDate.parse(request.get("deadline").toString());

        SavingsGoal goal = goalService.updateGoal(
                goalId, userId, name,
                targetAmount, savedAmount, deadline);

        return convertGoal(goal);
    }

    // Add Funds
    @PostMapping("/add-funds/{goalId}")
    public Map<String, Object> addFunds(
            @PathVariable Long goalId,
            @RequestBody Map<String, String> request) {

        Long userId = Long.parseLong(request.get("userId"));

        BigDecimal amount =
                new BigDecimal(request.get("amount"));

        SavingsGoal goal =
                goalService.addFunds(goalId, userId, amount);

        return convertGoal(goal);
    }

    // Delete Goal
    @DeleteMapping("/delete/{goalId}")
    public Map<String, Object> deleteGoal(
            @PathVariable Long goalId,
            @RequestParam Long userId) {

        goalService.deleteGoal(goalId, userId);

        return Map.of(
                "message", "Savings goal deleted successfully"
        );
    }

    // Convert Entity to JSON Response
    private Map<String, Object> convertGoal(SavingsGoal goal) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", goal.getId());
        response.put("name", goal.getName());
        response.put("targetAmount", goal.getTargetAmount());
        response.put("savedAmount", goal.getSavedAmount());
        response.put("deadline", goal.getDeadline());

        return response;
    }
}
