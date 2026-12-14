package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.Transaction;
import com.finmind.finmind.repository.TransactionRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
public class FinancialInsightsService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final int MIN_HISTORY_MONTHS = 2;

    public FinancialInsightsService(
            TransactionRepository transactionRepository,
            UserRepository userRepository) {

        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    // ==========================================
    // EXISTING FINANCIAL INSIGHTS
    // ==========================================

    public Map<String, Object> generateInsights(
            Long userId, int month, int year) {

        validateUser(userId);
        validateMonthYear(month, year);

        YearMonth selectedMonth = YearMonth.of(year, month);

        LocalDate startDate = selectedMonth.atDay(1);
        LocalDate endDate = selectedMonth.atEndOfMonth();

        List<Transaction> transactions =
                transactionRepository.findByUserId(userId);

        List<Transaction> expenses = transactions.stream()
                .filter(t -> isType(t, "EXPENSE"))
                .filter(t -> isInRange(t, startDate, endDate))
                .toList();

        List<Transaction> income = transactions.stream()
                .filter(t -> isType(t, "INCOME"))
                .filter(t -> isInRange(t, startDate, endDate))
                .toList();

        BigDecimal totalIncome = sum(income);
        BigDecimal totalExpenses = sum(expenses);

        BigDecimal balance = totalIncome.subtract(totalExpenses);

        Map<String, BigDecimal> categorySpending =
                calculateCategoryTotals(expenses);

        String highestCategory = "No expenses recorded";
        BigDecimal highestAmount = ZERO;

        for (Map.Entry<String, BigDecimal> entry :
                categorySpending.entrySet()) {

            if (entry.getValue().compareTo(highestAmount) > 0) {
                highestAmount = entry.getValue();
                highestCategory = entry.getKey();
            }
        }

        List<Map<String, Object>> unusualExpenses =
                new ArrayList<>();

        if (expenses.size() >= 3) {

            BigDecimal average = totalExpenses.divide(
                    BigDecimal.valueOf(expenses.size()),
                    2,
                    RoundingMode.HALF_UP);

            BigDecimal limit = average.multiply(
                    BigDecimal.valueOf(2));

            for (Transaction t : expenses) {

                if (t.getAmount().compareTo(limit) > 0) {

                    Map<String, Object> item =
                            new LinkedHashMap<>();

                    item.put("category", t.getCategory());
                    item.put("amount", t.getAmount());
                    item.put("date", t.getTransactionDate());
                    item.put("message",
                            "This expense is more than twice your average transaction amount.");

                    unusualExpenses.add(item);
                }
            }
        }

        List<String> suggestions = new ArrayList<>();

        if (totalExpenses.compareTo(ZERO) == 0) {

            suggestions.add(
                    "Start recording your expenses to understand your spending habits.");

        } else {

            if (totalIncome.compareTo(ZERO) > 0
                    && totalExpenses.compareTo(totalIncome) >= 0) {

                suggestions.add(
                        "Your expenses are equal to or greater than your income. Consider reducing non-essential spending.");

            } else if (totalIncome.compareTo(ZERO) > 0) {

                suggestions.add(
                        "Your income is higher than your expenses. Consider saving part of your remaining balance.");
            }

            if (!"No expenses recorded".equals(highestCategory)) {

                suggestions.add(
                        "Your highest spending category is "
                        + highestCategory
                        + ". Review this category for possible savings.");
            }

            if (!unusualExpenses.isEmpty()) {

                suggestions.add(
                        "You have unusually high expenses. Review them carefully.");
            }
        }

        if (suggestions.isEmpty()) {
            suggestions.add(
                    "Continue tracking your income and expenses.");
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("userId", userId);
        result.put("month", month);
        result.put("year", year);
        result.put("totalIncome", totalIncome);
        result.put("totalExpenses", totalExpenses);
        result.put("balance", balance);
        result.put("categorySpending", categorySpending);
        result.put("highestSpendingCategory", highestCategory);
        result.put("highestCategoryAmount", highestAmount);
        result.put("unusualExpenses", unusualExpenses);
        result.put("savingSuggestions", suggestions);

        return result;
    }

    // ==========================================
    // MONTHLY FORECAST
    // ==========================================

    public Map<String, Object> generateMonthlyForecast(
            Long userId, int month, int year) {

        validateUser(userId);
        validateMonthYear(month, year);

        YearMonth selected = YearMonth.of(year, month);

        LocalDate start = selected.atDay(1);
        LocalDate end = selected.atEndOfMonth();

        LocalDate today = LocalDate.now();

        List<Transaction> transactions =
                transactionRepository.findByUserId(userId);

        List<Transaction> actualTransactions =
                transactions.stream()
                        .filter(t -> isInRange(t, start, end))
                        .toList();

        BigDecimal actualIncome =
                sumByType(actualTransactions, "INCOME");

        BigDecimal actualExpenses =
                sumByType(actualTransactions, "EXPENSE");

        BigDecimal actualSavings =
                actualIncome.subtract(actualExpenses);

        boolean currentMonth =
                selected.equals(YearMonth.from(today));

        boolean futureMonth =
                selected.isAfter(YearMonth.from(today));

        int elapsedDays = currentMonth
                ? today.getDayOfMonth()
                : selected.isBefore(YearMonth.from(today))
                    ? selected.lengthOfMonth()
                    : 0;

        int remainingDays = currentMonth
                ? selected.lengthOfMonth() - elapsedDays
                : 0;

        // Previous three months only.
        List<YearMonth> historyMonths =
                getPreviousMonths(selected);

        int historyCount = countHistoricalMonths(
                transactions, historyMonths);

        BigDecimal historicalIncome =
                weightedAverage(
                        transactions, historyMonths, "INCOME");

        BigDecimal historicalExpenses =
                weightedAverage(
                        transactions, historyMonths, "EXPENSE");

        BigDecimal predictedIncome = null;
        BigDecimal predictedExpenses = null;
        BigDecimal predictedSavings = null;

        String status;
        String message;

        if (!currentMonth && !futureMonth) {

            // Past month: actual recorded amounts.
            predictedIncome = actualIncome;
            predictedExpenses = actualExpenses;
            predictedSavings = actualSavings;

            status = "ACTUAL";

            message = "Showing actual recorded transaction totals.";

        } else if (historyCount < MIN_HISTORY_MONTHS) {

            // Do not invent a prediction.
            status = "INSUFFICIENT_DATA";

            message = "More historical transaction data is needed. "
                    + "Record transactions across at least two previous months "
                    + "to enable forecasting.";

        } else if (currentMonth) {

            predictedIncome = projectCurrentMonth(
                    actualIncome,
                    historicalIncome,
                    elapsedDays,
                    selected.lengthOfMonth());

            predictedExpenses = projectCurrentMonth(
                    actualExpenses,
                    historicalExpenses,
                    elapsedDays,
                    selected.lengthOfMonth());

            predictedSavings =
                    predictedIncome.subtract(predictedExpenses);

            status = "ESTIMATE";

            message = "Month-end estimate based on your recent "
                    + "transaction history and current spending pace.";

        } else {

            // Future month: historical average.
            predictedIncome = historicalIncome;
            predictedExpenses = historicalExpenses;

            predictedSavings =
                    predictedIncome.subtract(predictedExpenses);

            status = "PREDICTED";

            message = "Prediction based on your recent "
                    + "historical monthly averages.";
        }

        Map<String, BigDecimal> actualCategorySpending =
                calculateCategoryTotals(
                        actualTransactions.stream()
                                .filter(t -> isType(t, "EXPENSE"))
                                .toList());

        Map<String, BigDecimal> categoryForecast =
                historyCount >= MIN_HISTORY_MONTHS
                        ? forecastCategories(transactions, historyMonths)
                        : new LinkedHashMap<>();

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put("userId", userId);
        result.put("month", month);
        result.put("year", year);

        result.put("forecastStatus", status);

        result.put("actualIncome", money(actualIncome));
        result.put("actualExpenses", money(actualExpenses));
        result.put("actualSavings", money(actualSavings));

        result.put("predictedIncome", predictedIncome == null
                ? null : money(predictedIncome));

        result.put("predictedExpenses", predictedExpenses == null
                ? null : money(predictedExpenses));

        result.put("predictedSavings", predictedSavings == null
                ? null : money(predictedSavings));

        result.put("actualCategorySpending", actualCategorySpending);
        result.put("categoryForecast", categoryForecast);

        result.put("historicalMonthsUsed", historyCount);
        result.put("confidence", getConfidence(historyCount));

        result.put("elapsedDays", elapsedDays);
        result.put("remainingDays", remainingDays);

        result.put("message", message);

        return result;
    }

    // ==========================================
    // YEARLY FORECAST
    // ==========================================

    public Map<String, Object> generateYearlyForecast(
            Long userId, int year) {

        validateUser(userId);

        if (year < 2000 || year > 9999) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid year");
        }

        List<Transaction> transactions =
                transactionRepository.findByUserId(userId);

        YearMonth currentMonth =
                YearMonth.from(LocalDate.now());

        BigDecimal actualYearIncome = ZERO;
        BigDecimal actualYearExpenses = ZERO;

        BigDecimal predictedYearIncome = ZERO;
        BigDecimal predictedYearExpenses = ZERO;

        boolean completeForecast = true;

        Map<String, Object> monthlyForecasts =
                new LinkedHashMap<>();

        for (int month = 1; month <= 12; month++) {

            YearMonth selected =
                    YearMonth.of(year, month);

            Map<String, Object> monthly =
                    generateMonthlyForecast(userId, month, year);

            monthlyForecasts.put(
                    selected.toString(), monthly);

            BigDecimal actualIncome =
                    (BigDecimal) monthly.get("actualIncome");

            BigDecimal actualExpenses =
                    (BigDecimal) monthly.get("actualExpenses");

            actualYearIncome =
                    actualYearIncome.add(actualIncome);

            actualYearExpenses =
                    actualYearExpenses.add(actualExpenses);

            BigDecimal predictedIncome =
                    (BigDecimal) monthly.get("predictedIncome");

            BigDecimal predictedExpenses =
                    (BigDecimal) monthly.get("predictedExpenses");

            if (predictedIncome == null
                    || predictedExpenses == null) {

                completeForecast = false;

            } else {

                predictedYearIncome =
                        predictedYearIncome.add(predictedIncome);

                predictedYearExpenses =
                        predictedYearExpenses.add(predictedExpenses);
            }
        }

        int historyCount = countHistoricalMonths(
                transactions,
                getPreviousMonths(currentMonth));

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put("userId", userId);
        result.put("year", year);

        result.put("actualYearToDateIncome",
                money(actualYearIncome));

        result.put("actualYearToDateExpenses",
                money(actualYearExpenses));

        result.put("actualYearToDateSavings",
                money(actualYearIncome.subtract(actualYearExpenses)));

        // Full-year totals are shown only when all 12 months
        // have actual or sufficiently supported predicted values.
        result.put("yearlyPredictedIncome",
                completeForecast
                        ? money(predictedYearIncome) : null);

        result.put("yearlyPredictedExpenses",
                completeForecast
                        ? money(predictedYearExpenses) : null);

        result.put("yearlyPredictedSavings",
                completeForecast
                        ? money(predictedYearIncome.subtract(
                                predictedYearExpenses)) : null);

        result.put("averageMonthlyExpenses",
                completeForecast
                        ? money(predictedYearExpenses.divide(
                                BigDecimal.valueOf(12),
                                2,
                                RoundingMode.HALF_UP))
                        : null);

        result.put("forecastStatus",
                completeForecast
                        ? "AVAILABLE"
                        : "INSUFFICIENT_DATA");

        result.put("confidence", getConfidence(historyCount));

        result.put("historicalMonthsUsed", historyCount);

        result.put("monthlyForecasts", monthlyForecasts);

        result.put("message",
                completeForecast
                        ? "Yearly forecast calculated from actual records and supported historical estimates."
                        : "Complete yearly prediction is unavailable because some months lack sufficient historical data.");

        return result;
    }

    // ==========================================
    // CURRENT MONTH PROJECTION
    // ==========================================

    private BigDecimal projectCurrentMonth(
            BigDecimal actual,
            BigDecimal historicalAverage,
            int elapsedDays,
            int totalDays) {

        if (elapsedDays <= 0 || totalDays <= 0) {
            return historicalAverage;
        }

        BigDecimal dailyProjection = actual
                .multiply(BigDecimal.valueOf(totalDays))
                .divide(
                        BigDecimal.valueOf(elapsedDays),
                        2,
                        RoundingMode.HALF_UP);

        BigDecimal actualWeight =
                BigDecimal.valueOf(Math.min(elapsedDays, 15))
                        .divide(
                                BigDecimal.valueOf(15),
                                4,
                                RoundingMode.HALF_UP);

        BigDecimal historyWeight =
                BigDecimal.ONE.subtract(actualWeight);

        return dailyProjection.multiply(actualWeight)
                .add(historicalAverage.multiply(historyWeight))
                .setScale(2, RoundingMode.HALF_UP);
    }

    // ==========================================
    // HISTORICAL WEIGHTED AVERAGE
    // ==========================================

    private BigDecimal weightedAverage(
            List<Transaction> transactions,
            List<YearMonth> months,
            String type) {

        BigDecimal total = ZERO;
        BigDecimal totalWeight = ZERO;

        BigDecimal[] weights = {
                new BigDecimal("0.50"),
                new BigDecimal("0.30"),
                new BigDecimal("0.20")
        };

        for (int i = 0; i < months.size(); i++) {

            YearMonth month = months.get(i);

            boolean hasData = transactions.stream()
                    .anyMatch(t -> isInRange(
                            t, month.atDay(1), month.atEndOfMonth()));

            if (!hasData) {
                continue;
            }

            BigDecimal monthlyTotal = sumByType(
                    transactions.stream()
                            .filter(t -> isInRange(
                                    t,
                                    month.atDay(1),
                                    month.atEndOfMonth()))
                            .toList(),
                    type);

            total = total.add(
                    monthlyTotal.multiply(weights[i]));

            totalWeight = totalWeight.add(weights[i]);
        }

        if (totalWeight.compareTo(ZERO) == 0) {
            return ZERO;
        }

        return total.divide(
                totalWeight, 2, RoundingMode.HALF_UP);
    }

    // ==========================================
    // CATEGORY FORECAST
    // ==========================================

    private Map<String, BigDecimal> forecastCategories(
            List<Transaction> transactions,
            List<YearMonth> months) {

        Map<String, BigDecimal> totals =
                new LinkedHashMap<>();

        BigDecimal totalWeight = ZERO;

        BigDecimal[] weights = {
                new BigDecimal("0.50"),
                new BigDecimal("0.30"),
                new BigDecimal("0.20")
        };

        for (int i = 0; i < months.size(); i++) {

            YearMonth month = months.get(i);

            boolean hasData = transactions.stream()
                    .anyMatch(t -> isInRange(
                            t, month.atDay(1), month.atEndOfMonth()));

            if (!hasData) {
                continue;
            }

            totalWeight = totalWeight.add(weights[i]);

            for (Transaction t : transactions) {

                if (!isType(t, "EXPENSE")
                        || !isInRange(
                                t,
                                month.atDay(1),
                                month.atEndOfMonth())) {
                    continue;
                }

                totals.merge(
                        t.getCategory(),
                        t.getAmount().multiply(weights[i]),
                        BigDecimal::add);
            }
        }

        if (totalWeight.compareTo(ZERO) == 0) {
            return new LinkedHashMap<>();
        }

        BigDecimal weight = totalWeight;

        totals.replaceAll((category, amount) ->
                money(amount.divide(
                        weight, 2, RoundingMode.HALF_UP)));

        return totals;
    }

    // ==========================================
    // HISTORY HELPERS
    // ==========================================

    private List<YearMonth> getPreviousMonths(
            YearMonth selected) {

        List<YearMonth> months = new ArrayList<>();

        for (int i = 1; i <= 3; i++) {
            months.add(selected.minusMonths(i));
        }

        return months;
    }

    private int countHistoricalMonths(
            List<Transaction> transactions,
            List<YearMonth> months) {

        int count = 0;

        for (YearMonth month : months) {

            boolean hasData = transactions.stream()
                    .anyMatch(t -> isInRange(
                            t,
                            month.atDay(1),
                            month.atEndOfMonth()));

            if (hasData) {
                count++;
            }
        }

        return count;
    }

    private String getConfidence(int count) {

        if (count >= 3) {
            return "HIGH";
        }

        if (count == 2) {
            return "MODERATE";
        }

        if (count == 1) {
            return "LOW";
        }

        return "INSUFFICIENT_DATA";
    }

    // ==========================================
    // COMMON HELPERS
    // ==========================================

    private boolean isType(
            Transaction t, String type) {

        return t.getType() != null
                && t.getType().equalsIgnoreCase(type);
    }

    private boolean isInRange(
            Transaction t,
            LocalDate start,
            LocalDate end) {

        return t.getTransactionDate() != null
                && !t.getTransactionDate().isBefore(start)
                && !t.getTransactionDate().isAfter(end);
    }

    private BigDecimal sum(
            List<Transaction> transactions) {

        return transactions.stream()
                .map(Transaction::getAmount)
                .filter(amount -> amount != null)
                .reduce(ZERO, BigDecimal::add);
    }

    private BigDecimal sumByType(
            List<Transaction> transactions,
            String type) {

        return sum(transactions.stream()
                .filter(t -> isType(t, type))
                .toList());
    }

    private Map<String, BigDecimal> calculateCategoryTotals(
            List<Transaction> transactions) {

        Map<String, BigDecimal> result =
                new LinkedHashMap<>();

        for (Transaction t : transactions) {

            if (t.getCategory() != null
                    && t.getAmount() != null) {

                result.merge(
                        t.getCategory(),
                        t.getAmount(),
                        BigDecimal::add);
            }
        }

        return result;
    }

    private BigDecimal money(BigDecimal amount) {

        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private void validateUser(Long userId) {

        if (!userRepository.existsById(userId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found");
        }
    }

    private void validateMonthYear(
            int month, int year) {

        if (month < 1 || month > 12 || year < 2000) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid month or year");
        }
    }
}