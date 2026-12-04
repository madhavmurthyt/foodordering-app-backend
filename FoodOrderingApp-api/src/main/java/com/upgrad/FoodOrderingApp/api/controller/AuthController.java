package com.upgrad.FoodOrderingApp.api.controller;

import com.upgrad.FoodOrderingApp.service.business.PasswordResetService;
import com.upgrad.FoodOrderingApp.service.entity.CustomerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@CrossOrigin
@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${app.reset-password-url:http://localhost:3000/reset-password}")
    private String resetPasswordUrl;

    @Value("${spring.mail.host:}")
    private String smtpHost;

    @CrossOrigin
    @RequestMapping(method = RequestMethod.POST, path = "/forgot-password",
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> forgotPassword(@RequestBody Map<String, Object> request) {
        String email = (String) request.get("email");
        if (email == null || email.isBlank()) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "FPW-001");
            error.put("message", "Email is required");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        String rawToken = passwordResetService.createResetToken(email.trim().toLowerCase());

        if (rawToken != null) {
            String resetLink = resetPasswordUrl + "?token=" + rawToken;
            sendResetEmail(email, resetLink);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("message", "If an account with that email exists, a password reset link has been sent.");
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    @CrossOrigin
    @RequestMapping(method = RequestMethod.POST, path = "/reset-password",
            consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> resetPassword(@RequestBody Map<String, Object> request) {
        String token = (String) request.get("token");
        String newPassword = (String) request.get("new_password");

        if (token == null || token.isBlank()) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RPW-001");
            error.put("message", "Token is required");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }
        if (newPassword == null || newPassword.isBlank()) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RPW-002");
            error.put("message", "New password is required");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }
        if (newPassword.length() < 8 || !newPassword.matches(".*[A-Z].*")
                || !newPassword.matches(".*[0-9].*") || !newPassword.matches(".*[#@$%&*!^].*")) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RPW-003");
            error.put("message", "Password must be at least 8 chars with one uppercase, one digit, and one special character (#@$%&*!^)");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        CustomerEntity customer = passwordResetService.resetPassword(token, newPassword);
        if (customer == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("code", "RPW-004");
            error.put("message", "Invalid or expired reset token");
            return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("message", "PASSWORD RESET SUCCESSFULLY");
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    private void sendResetEmail(String email, String resetLink) {
        if (smtpHost == null || smtpHost.isBlank() || mailSender == null) {
            log.info("SMTP not configured — reset link for {}: {}", email, resetLink);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo(email);
            message.setSubject("Password Reset — Food Ordering App");
            message.setText("Click the link below to reset your password:\n\n" + resetLink
                    + "\n\nThis link expires in 1 hour. If you didn't request this, ignore this email.");
            mailSender.send(message);
        } catch (Exception e) {
            log.warn("Failed to send reset email to {}: {}", email, e.getMessage());
            log.info("Fallback — reset link for {}: {}", email, resetLink);
        }
    }
}
