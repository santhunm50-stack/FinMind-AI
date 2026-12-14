package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.SavingsGoal;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.SavingsGoalRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
@Transactional
public class SavingsGoalService {

    private final SavingsGoalRepository goalRepository;
    private final UserRepository userRepository;

    public SavingsGoalService(
            SavingsGoalRepository goalRepository,
            UserRepository userRepository) {

        this.goalRepository = goalRepository;
        this.userRepository = userRepository;
    }

    // Create a Savings Goal
    public SavingsGoal createGoal(
            Long userId,
            String name,
            BigDecimal targetAmount,
            BigDecimal savedAmount,
            java.time.LocalDate deadline) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));

        validateGoal(name, targetAmount, savedAmount);

        SavingsGoal goal = new SavingsGoal();

        goal.setUser(user);
        goal.setName(name.trim());
        goal.setTargetAmount(targetAmount);
        goal.setSavedAmount(savedAmount);
        goal.setDeadline(deadline);

        return goalRepository.save(goal);
    }

    // Get All Goals for a User
    @Transactional(readOnly = true)
    public List<SavingsGoal> getGoals(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "User not found");
        }

        return goalRepository.findByUserId(userId);
    }

    // Update an Existing Goal
    public SavingsGoal updateGoal(
            Long goalId,
            Long userId,
            String name,
            BigDecimal targetAmount,
            BigDecimal savedAmount,
            java.time.LocalDate deadline) {

        SavingsGoal goal = findOwnedGoal(goalId, userId);

        validateGoal(name, targetAmount, savedAmount);

        goal.setName(name.trim());
        goal.setTargetAmount(targetAmount);
        goal.setSavedAmount(savedAmount);
        goal.setDeadline(deadline);

        return goalRepository.save(goal);
    }

    // Add Funds to a Goal
    public SavingsGoal addFunds(
            Long goalId,
            Long userId,
            BigDecimal amount) {

        if (amount == null ||
                amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Amount must be greater than zero");
        }

        SavingsGoal goal = findOwnedGoal(goalId, userId);

        goal.setSavedAmount(
                goal.getSavedAmount().add(amount));

        return goalRepository.save(goal);
    }

    // Delete a Goal
    public void deleteGoal(Long goalId, Long userId) {

        SavingsGoal goal = findOwnedGoal(goalId, userId);

        goalRepository.delete(goal);
    }

    // Check Goal Ownership
    private SavingsGoal findOwnedGoal(
            Long goalId,
            Long userId) {

        return goalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Savings goal not found"));
    }

    // Validate Goal Details
    private void validateGoal(
            String name,
            BigDecimal targetAmount,
            BigDecimal savedAmount) {

        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Goal name is required");
        }

        if (name.trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Goal name must not exceed 100 characters");
        }

        if (targetAmount == null ||
                targetAmount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Target amount must be greater than zero");
        }

        if (savedAmount == null ||
                savedAmount.compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Saved amount cannot be negative");
        }
    }
}