package com.finmind.finmind.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.service.FinancialInsightsService;

@RestController
@RequestMapping("/api/insights")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class FinancialInsightsController {

    private final FinancialInsightsService financialInsightsService;

    public FinancialInsightsController(
            FinancialInsightsService financialInsightsService) {
        this.financialInsightsService = financialInsightsService;
    }

    // Existing financial insights
    @GetMapping("/{userId}")
    public Map<String, Object> getInsights(
            @PathVariable Long userId,
            @RequestParam int month,
            @RequestParam int year) {

        return financialInsightsService.generateInsights(
                userId, month, year);
    }

    // Monthly financial forecast
    @GetMapping("/{userId}/monthly-forecast")
    public Map<String, Object> getMonthlyForecast(
            @PathVariable Long userId,
            @RequestParam int month,
            @RequestParam int year) {

        return financialInsightsService.generateMonthlyForecast(
                userId, month, year);
    }

    // Yearly financial forecast
    @GetMapping("/{userId}/yearly-forecast")
    public Map<String, Object> getYearlyForecast(
            @PathVariable Long userId,
            @RequestParam int year) {

        return financialInsightsService.generateYearlyForecast(
                userId, year);
    }
}