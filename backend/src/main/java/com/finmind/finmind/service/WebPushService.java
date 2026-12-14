package com.finmind.finmind.service;

import com.finmind.finmind.entity.PushSubscription;
import com.finmind.finmind.repository.PushSubscriptionRepository;

import nl.martijndwars.webpush.PushService;
import nl.martijndwars.webpush.Notification;

import org.apache.http.HttpResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class WebPushService {

    private final PushSubscriptionRepository subscriptionRepository;

    @Value("${finmind.vapid.public-key}")
    private String publicKey;

    @Value("${finmind.vapid.private-key}")
    private String privateKey;

    @Value("${finmind.vapid.subject}")
    private String subject;

    public WebPushService(
            PushSubscriptionRepository subscriptionRepository) {

        this.subscriptionRepository = subscriptionRepository;
    }

    public void sendPushToUser(
            Long userId,
            String title,
            String message) {

        List<PushSubscription> subscriptions =
                subscriptionRepository.findByUser_Id(userId);

        if (subscriptions.isEmpty()) {
            System.out.println(
                    "No browser subscriptions found for user: " + userId);
            return;
        }

        String payload = """
                {
                  "title": "%s",
                  "body": "%s",
                  "url": "/index.html"
                }
                """.formatted(
                escapeJson(title),
                escapeJson(message)
        );

        for (PushSubscription subscription : subscriptions) {

            try {

                PushService pushService =
                        new PushService(publicKey, privateKey, subject);

                Notification notification = new Notification(
                        subscription.getEndpoint(),
                        subscription.getPublicKey(),
                        subscription.getAuthToken(),
                        payload.getBytes(StandardCharsets.UTF_8)
                );

                HttpResponse response = pushService.send(notification);

                int statusCode =
                        response.getStatusLine().getStatusCode();

                System.out.println(
                        "Push notification response: " + statusCode);

                if (statusCode == 404 || statusCode == 410) {

                    subscriptionRepository.delete(subscription);

                    System.out.println(
                            "Expired browser subscription removed.");
                }

            } catch (Exception e) {

                System.err.println(
                        "Push notification failed: " + e.getMessage());

            }
        }
    }

    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}