package com.finmind.finmind.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.finmind.finmind.entity.Reminder;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.ReminderRepository;
import com.finmind.finmind.repository.UserRepository;

@Service
@Transactional
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public ReminderService(
            ReminderRepository reminderRepository,
            UserRepository userRepository,
            NotificationService notificationService) {

        this.reminderRepository = reminderRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    // CREATE REMINDER

    public Reminder createReminder(
            Long userId,
            String title,
            LocalDate dueDate,
            BigDecimal amount) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));

        validateReminder(title, dueDate, amount);

        Reminder reminder = new Reminder();

        reminder.setUser(user);
        reminder.setTitle(title.trim());
        reminder.setDueDate(dueDate);
        reminder.setAmount(
                amount == null ? BigDecimal.ZERO : amount
        );
        reminder.setDone(false);

        return reminderRepository.save(reminder);
    }

    // GET USER REMINDERS

    @Transactional(readOnly = true)
    public List<Reminder> getReminders(Long userId) {

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
            );
        }

        return reminderRepository
                .findByUser_IdOrderByDueDateAsc(userId);
    }

    // UPDATE REMINDER

    public Reminder updateReminder(
            Long reminderId,
            Long userId,
            String title,
            LocalDate dueDate,
            BigDecimal amount) {

        Reminder reminder = getOwnedReminder(reminderId, userId);

        validateReminder(title, dueDate, amount);

        reminder.setTitle(title.trim());
        reminder.setDueDate(dueDate);
        reminder.setAmount(
                amount == null ? BigDecimal.ZERO : amount
        );

        return reminderRepository.save(reminder);
    }

    // MARK REMINDER COMPLETED / PENDING

    public Reminder toggleReminder(
            Long reminderId,
            Long userId,
            boolean done) {

        Reminder reminder = getOwnedReminder(reminderId, userId);

        reminder.setDone(done);

        return reminderRepository.save(reminder);
    }

    // DELETE REMINDER

    public void deleteReminder(Long reminderId, Long userId) {

        Reminder reminder = getOwnedReminder(reminderId, userId);

        reminderRepository.delete(reminder);
    }

    // AUTOMATIC BILL REMINDER CHECK

    public void checkUpcomingReminders() {

        LocalDate tomorrow = LocalDate.now(
                ZoneId.of("Asia/Kolkata")
        ).plusDays(1);

        List<Reminder> reminders =
                reminderRepository.findByDoneFalseAndDueDate(tomorrow);

        for (Reminder reminder : reminders) {

            String key = "REMINDER:"
                    + reminder.getId()
                    + ":ONE_DAY_BEFORE";

            String message = "Your payment reminder '"
                    + reminder.getTitle()
                    + "' is due tomorrow."
                    + " Amount: "
                    + reminder.getAmount();

            notificationService.createNotification(
                    reminder.getUser(),
                    "Upcoming Bill Payment",
                    message,
                    "REMINDER",
                    key
            );
        }
    }

    // VALIDATION

    private void validateReminder(
            String title,
            LocalDate dueDate,
            BigDecimal amount) {

        if (title == null || title.trim().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reminder title is required"
            );
        }

        if (dueDate == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Due date is required"
            );
        }

        if (amount != null &&
                amount.compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Amount cannot be negative"
            );
        }
    }

    private Reminder getOwnedReminder(
            Long reminderId,
            Long userId) {

        return reminderRepository
                .findByIdAndUser_Id(reminderId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reminder not found"
                ));
    }
}