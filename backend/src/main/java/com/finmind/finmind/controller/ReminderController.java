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

import com.finmind.finmind.entity.Reminder;
import com.finmind.finmind.service.ReminderService;

@RestController
@RequestMapping("/api/reminders")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    // CREATE

    @PostMapping("/create")
    public Map<String, Object> createReminder(
            @RequestBody ReminderRequest request) {

        Reminder reminder = reminderService.createReminder(
                request.userId(),
                request.title(),
                request.dueDate(),
                request.amount()
        );

        return convert(reminder);
    }

    // GET USER REMINDERS

    @GetMapping("/user/{userId}")
    public List<Map<String, Object>> getReminders(
            @PathVariable Long userId) {

        return reminderService.getReminders(userId)
                .stream()
                .map(this::convert)
                .toList();
    }

    // UPDATE

    @PutMapping("/update/{reminderId}")
    public Map<String, Object> updateReminder(
            @PathVariable Long reminderId,
            @RequestBody ReminderRequest request) {

        Reminder reminder = reminderService.updateReminder(
                reminderId,
                request.userId(),
                request.title(),
                request.dueDate(),
                request.amount()
        );

        return convert(reminder);
    }

    // COMPLETE / UNCOMPLETE

    @PutMapping("/toggle/{reminderId}")
    public Map<String, Object> toggleReminder(
            @PathVariable Long reminderId,
            @RequestParam Long userId,
            @RequestParam boolean done) {

        Reminder reminder = reminderService.toggleReminder(
                reminderId,
                userId,
                done
        );

        return convert(reminder);
    }

    // DELETE

    @DeleteMapping("/delete/{reminderId}")
    public Map<String, String> deleteReminder(
            @PathVariable Long reminderId,
            @RequestParam Long userId) {

        reminderService.deleteReminder(reminderId, userId);

        return Map.of(
                "message",
                "Reminder deleted successfully"
        );
    }

    // RESPONSE

    private Map<String, Object> convert(Reminder reminder) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", reminder.getId());
        response.put("title", reminder.getTitle());
        response.put("date", reminder.getDueDate());
        response.put("amount", reminder.getAmount());
        response.put("done", reminder.isDone());

        return response;
    }

    public record ReminderRequest(
            Long userId,
            String title,
            LocalDate dueDate,
            BigDecimal amount
    ) {}
}