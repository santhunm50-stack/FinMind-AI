package com.finmind.finmind.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.service.FinancialSummaryService;

@RestController
@RequestMapping("/api/summary")

public class FinancialSummaryController {

    private final FinancialSummaryService summaryService;

    public FinancialSummaryController(
            FinancialSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    // Get Financial Summary
    @GetMapping("/{userId}")
    public Map<String, Object> getFinancialSummary(
            @PathVariable Long userId) {

        return summaryService.getFinancialSummary(userId);
    }
}