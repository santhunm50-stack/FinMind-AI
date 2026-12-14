package com.finmind.finmind.controller;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.entity.PushSubscription;
import com.finmind.finmind.entity.User;
import com.finmind.finmind.repository.PushSubscriptionRepository;
import com.finmind.finmind.repository.UserRepository;

@RestController
@RequestMapping("/api/push")
@CrossOrigin(
    origins = {
        "http://127.0.0.1:5501",
        "http://localhost:5501",
        "https://finmind-ai.netlify.app"
    },
    allowCredentials = "true"
)
public class PushSubscriptionController {

    private final PushSubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;

    @Value("${finmind.vapid.public-key}")
    private String publicKey;

    public PushSubscriptionController(
            PushSubscriptionRepository subscriptionRepository,
            UserRepository userRepository) {

        this.subscriptionRepository = subscriptionRepository;
        this.userRepository = userRepository;
    }

    // Return the public VAPID key to the frontend
    @GetMapping("/public-key")
    public ResponseEntity<?> getPublicKey() {
        return ResponseEntity.ok(
                Map.of("publicKey", publicKey)
        );
    }

    // Save or update a browser subscription
    @PostMapping("/subscribe")
    public ResponseEntity<?> subscribe(
            @RequestBody SubscribeRequest request) {

        if (request.userId() == null ||
                request.endpoint() == null ||
                request.keys() == null ||
                request.keys().p256dh() == null ||
                request.keys().auth() == null) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid subscription details"));
        }

        User user = userRepository.findById(request.userId())
                .orElse(null);

        if (user == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "User not found"));
        }

        PushSubscription subscription =
                subscriptionRepository
                        .findByEndpoint(request.endpoint())
                        .orElse(new PushSubscription());

        subscription.setUser(user);
        subscription.setEndpoint(request.endpoint());
        subscription.setPublicKey(request.keys().p256dh());
        subscription.setAuthToken(request.keys().auth());

        subscriptionRepository.save(subscription);

        return ResponseEntity.ok(
                Map.of("message", "Browser notifications enabled successfully")
        );
    }

    // Remove a browser subscription
    @PostMapping("/unsubscribe")
    public ResponseEntity<?> unsubscribe(
            @RequestBody UnsubscribeRequest request) {

        if (request.userId() == null || request.endpoint() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Invalid unsubscribe details"));
        }

        subscriptionRepository.deleteByEndpointAndUser_Id(
                request.endpoint(),
                request.userId()
        );

        return ResponseEntity.ok(
                Map.of("message", "Browser notifications disabled")
        );
    }

    public record SubscribeRequest(
            Long userId,
            String endpoint,
            SubscriptionKeys keys
    ) {}

    public record SubscriptionKeys(
            String p256dh,
            String auth
    ) {}

    public record UnsubscribeRequest(
            Long userId,
            String endpoint
    ) {}
}