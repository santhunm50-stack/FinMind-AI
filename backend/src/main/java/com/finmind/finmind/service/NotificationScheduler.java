package com.finmind.finmind.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class NotificationScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(NotificationScheduler.class);

    private final NotificationService notificationService;
    private final ReminderService reminderService;

    public NotificationScheduler(
            NotificationService notificationService,
            ReminderService reminderService) {

        this.notificationService = notificationService;
        this.reminderService = reminderService;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Kolkata")
    public void runDailyNotificationChecks() {

        logger.info("Starting FinMind automatic notification checks.");

        try {
            notificationService.checkBudgetAlerts();
            logger.info("Budget checks completed.");
        } catch (Exception e) {
            logger.error("Budget notification check failed.", e);
        }

        try {
            notificationService.checkSavingsGoalAlerts();
            logger.info("Savings goal checks completed.");
        } catch (Exception e) {
            logger.error("Savings goal notification check failed.", e);
        }

        try {
            reminderService.checkUpcomingReminders();
            logger.info("Bill reminder checks completed.");
        } catch (Exception e) {
            logger.error("Bill reminder check failed.", e);
        }

        try {
            notificationService.retryPendingEmails();
            logger.info("Pending email retry completed.");
        } catch (Exception e) {
            logger.error("Pending email retry failed.", e);
        }

        logger.info("FinMind automatic notification checks finished.");
    }
}