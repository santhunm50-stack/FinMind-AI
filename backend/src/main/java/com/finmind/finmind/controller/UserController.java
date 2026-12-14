package com.finmind.finmind.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.finmind.finmind.entity.User;
import com.finmind.finmind.service.UserService;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = {
    "http://127.0.0.1:5501",
    "http://localhost:5501",
    "https://finmind-ai.netlify.app"
})
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // User Registration API
    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody User user) {

        User savedUser = userService.registerUser(user);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Registration successful!");
        response.put("id", savedUser.getId());
        response.put("name", savedUser.getName());
        response.put("email", savedUser.getEmail());
        response.put("mobileNumber", savedUser.getMobileNumber());
        response.put("createdAt", savedUser.getCreatedAt());

        return response;
    }

    // User Login API
    @PostMapping("/login")
    public Map<String, Object> login(
            @RequestBody Map<String, String> request) {

        String identifier = request.get("identifier");

        // Backward compatibility with existing frontend requests
        if (identifier == null || identifier.isBlank()) {
            identifier = request.get("email");
        }

        if (identifier == null || identifier.isBlank()) {
            identifier = request.get("mobileNumber");
        }

        String password = request.get("password");

        User loggedInUser = userService.loginUser(identifier, password);

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("message", "Login successful!");
        response.put("id", loggedInUser.getId());
        response.put("name", loggedInUser.getName());
        response.put("email", loggedInUser.getEmail());
        response.put("mobileNumber", loggedInUser.getMobileNumber());

        return response;
    }
}