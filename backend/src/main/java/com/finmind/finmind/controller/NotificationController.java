package com.finmind.finmind.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.entity.Notification;
import com.finmind.finmind.service.NotificationService;

@RestController
@RequestMapping("/api/notifications")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(
            NotificationService notificationService) {

        this.notificationService = notificationService;
    }

    // =====================================
    // GET ALL NOTIFICATIONS
    // =====================================

    @GetMapping("/user/{userId}")
    public List<Map<String, Object>> getNotifications(
            @PathVariable Long userId) {

        return notificationService.getNotifications(userId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // =====================================
    // GET UNREAD COUNT
    // =====================================

    @GetMapping("/unread-count/{userId}")
    public Map<String, Object> getUnreadCount(
            @PathVariable Long userId) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put(
                "unreadCount",
                notificationService.getUnreadCount(userId)
        );

        return response;
    }

    // =====================================
    // MARK ONE NOTIFICATION AS READ
    // =====================================

    @PutMapping("/{notificationId}/read")
    public Map<String, String> markAsRead(
            @PathVariable Long notificationId,
            @RequestParam Long userId) {

        notificationService.markAsRead(notificationId, userId);

        return Map.of(
                "message",
                "Notification marked as read"
        );
    }

    // =====================================
    // MARK ALL NOTIFICATIONS AS READ
    // =====================================

    @PutMapping("/read-all/{userId}")
    public Map<String, String> markAllAsRead(
            @PathVariable Long userId) {

        notificationService.markAllAsRead(userId);

        return Map.of(
                "message",
                "All notifications marked as read"
        );
    }

    // =====================================
    // CONVERT ENTITY TO JSON RESPONSE
    // =====================================

    private Map<String, Object> convertToResponse(
            Notification notification) {

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("id", notification.getId());
        response.put("title", notification.getTitle());
        response.put("message", notification.getMessage());
        response.put("type", notification.getType());
        response.put("read", notification.isRead());
        response.put("emailSent", notification.isEmailSent());
        response.put("createdAt", notification.getCreatedAt());

        return response;
    }
}