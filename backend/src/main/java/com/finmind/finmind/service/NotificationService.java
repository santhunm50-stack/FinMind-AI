package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.Budget;
import com.finmind.finmind.entity.Notification;
import com.finmind.finmind.entity.SavingsGoal;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.BudgetRepository;
import com.finmind.finmind.repository.NotificationRepository;
import com.finmind.finmind.repository.SavingsGoalRepository;
import com.finmind.finmind.repository.TransactionRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final BudgetRepository budgetRepository;
    private final TransactionRepository transactionRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final NotificationEmailService emailService;
    private final WebPushService webPushService;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            BudgetRepository budgetRepository,
            TransactionRepository transactionRepository,
            SavingsGoalRepository savingsGoalRepository,
            NotificationEmailService emailService,
            WebPushService webPushService) {

        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.budgetRepository = budgetRepository;
        this.transactionRepository = transactionRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.emailService = emailService;
        this.webPushService = webPushService;
    }

    // =====================================
    // CREATE NOTIFICATION
    // =====================================

    public void createNotification(
            User user,
            String title,
            String message,
            String type,
            String deduplicationKey) {

        if (notificationRepository.existsByDeduplicationKey(
                deduplicationKey)) {
            return;
        }

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setDeduplicationKey(deduplicationKey);
        notification.setRead(false);

        notification = notificationRepository.save(notification);

        // Send email notification
        try {
            boolean sent =
                    emailService.sendNotificationEmail(notification);

            notification.setEmailSent(sent);
            notificationRepository.save(notification);

        } catch (Exception e) {
            System.err.println(
                    "Email notification failed: " + e.getMessage()
            );
        }

        // Send browser push notification
        try {
            webPushService.sendPushToUser(
                    user.getId(),
                    title,
                    message
            );

        } catch (Exception e) {
            System.err.println(
                    "Browser push notification failed: "
                            + e.getMessage()
            );
        }
    }

    // =====================================
    // GET USER NOTIFICATIONS
    // =====================================

    @Transactional(readOnly = true)
    public List<Notification> getNotifications(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            );
        }

        return notificationRepository
                .findTop100ByUser_IdOrderByCreatedAtDesc(userId);
    }

    // =====================================
    // GET UNREAD COUNT
    // =====================================

    @Transactional(readOnly = true)
    public long getUnreadCount(Long userId) {

        return notificationRepository
                .countByUser_IdAndReadFalse(userId);
    }

    // =====================================
    // MARK NOTIFICATION AS READ
    // =====================================

    public void markAsRead(Long notificationId, Long userId) {

        Notification notification = notificationRepository
                .findByIdAndUser_Id(notificationId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification not found"
                ));

        notification.setRead(true);

        notificationRepository.save(notification);
    }

    // =====================================
    // MARK ALL AS READ
    // =====================================

    public void markAllAsRead(Long userId) {

        List<Notification> notifications =
                notificationRepository
                        .findByUser_IdOrderByCreatedAtDesc(userId);

        notifications.forEach(notification ->
                notification.setRead(true)
        );

        notificationRepository.saveAll(notifications);
    }

    // =====================================
    // AUTOMATIC BUDGET ALERTS
    // =====================================

    public void checkBudgetAlerts() {

        LocalDate today = LocalDate.now();

        int month = today.getMonthValue();
        int year = today.getYear();

        List<Budget> budgets = budgetRepository.findAll();

        for (Budget budget : budgets) {

            if (budget.getMonth() != month ||
                    budget.getYear() != year) {
                continue;
            }

            BigDecimal limit = budget.getAmountLimit();

            if (limit == null ||
                    limit.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            Long userId = budget.getUser().getId();

            BigDecimal spent =
                    transactionRepository.getCategoryExpenseTotal(
                            userId,
                            budget.getCategory(),
                            today.withDayOfMonth(1),
                            today.withDayOfMonth(today.lengthOfMonth())
                    );

            if (spent == null) {
                spent = BigDecimal.ZERO;
            }

            double percentage = spent
                    .multiply(BigDecimal.valueOf(100))
                    .divide(limit, 2, java.math.RoundingMode.HALF_UP)
                    .doubleValue();

            int[] thresholds = {80, 90, 100};

            for (int threshold : thresholds) {

                if (percentage >= threshold) {

                    String title;
                    String message;

                    if (threshold == 80) {
                        title = "Budget Warning";
                        message = "You have used 80% or more of your "
                                + budget.getCategory()
                                + " budget.";
                    } else if (threshold == 90) {
                        title = "Budget Critical Alert";
                        message = "You have used 90% or more of your "
                                + budget.getCategory()
                                + " budget. Reduce unnecessary spending.";
                    } else {
                        title = "Budget Exceeded";
                        message = "Your "
                                + budget.getCategory()
                                + " budget has reached or exceeded its limit.";
                    }

                    String key = "BUDGET:"
                            + budget.getId()
                            + ":"
                            + year
                            + ":"
                            + month
                            + ":"
                            + threshold;

                    createNotification(
                            budget.getUser(),
                            title,
                            message,
                            "BUDGET",
                            key
                    );
                }
            }
        }
    }

    // =====================================
    // AUTOMATIC SAVINGS GOAL ALERTS
    // =====================================

    public void checkSavingsGoalAlerts() {

        List<SavingsGoal> goals = savingsGoalRepository.findAll();

        int[] milestones = {50, 75, 100};

        for (SavingsGoal goal : goals) {

            BigDecimal target = goal.getTargetAmount();
            BigDecimal saved = goal.getSavedAmount();

            if (target == null ||
                    target.compareTo(BigDecimal.ZERO) <= 0 ||
                    saved == null) {
                continue;
            }

            double percentage = saved
                    .multiply(BigDecimal.valueOf(100))
                    .divide(target, 2, java.math.RoundingMode.HALF_UP)
                    .doubleValue();

            for (int milestone : milestones) {

                if (percentage >= milestone) {

                    String title = "Savings Goal Progress";

                    String message = "Congratulations! Your savings goal '"
                            + goal.getName()
                            + "' has reached "
                            + milestone
                            + "%.";

                    String key = "GOAL:"
                            + goal.getId()
                            + ":"
                            + milestone;

                    createNotification(
                            goal.getUser(),
                            title,
                            message,
                            "SAVINGS",
                            key
                    );
                }
            }
        }
    }

    // =====================================
    // RETRY FAILED EMAILS
    // =====================================

    public void retryPendingEmails() {

        List<Notification> pending =
                notificationRepository
                        .findTop100ByEmailSentFalseAndUser_EmailVerifiedTrueOrderByCreatedAtAsc();

        for (Notification notification : pending) {

            boolean sent =
                    emailService.sendNotificationEmail(notification);

            if (sent) {
                notification.setEmailSent(true);
                notificationRepository.save(notification);
            }
        }
    }
}