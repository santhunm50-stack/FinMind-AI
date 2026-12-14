package com.finmind.finmind.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import com.finmind.finmind.entity.Notification;
import com.finmind.finmind.entity.User;

@Service
public class NotificationEmailService {

    private static final Logger logger =
            LoggerFactory.getLogger(NotificationEmailService.class);

    private final JavaMailSender mailSender;

    public NotificationEmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public boolean sendNotificationEmail(Notification notification) {

        User user = notification.getUser();

        if (user == null ||
                user.getEmail() == null ||
                user.getEmail().isBlank() ||
                !user.isEmailVerified()) {

            logger.info("Email skipped: user email is unavailable or unverified.");
            return false;
        }

        try {

            SimpleMailMessage message = new SimpleMailMessage();

            message.setTo(user.getEmail());

            message.setSubject(
                    "FinMind AI - " + notification.getTitle()
            );

            message.setText(
                    "Hello " + user.getName() + ",\n\n"

                    + notification.getMessage()

                    + "\n\n"
                    + "Open FinMind AI to view your notification details.\n\n"

                    + "Regards,\n"
                    + "FinMind AI Team"
            );

            mailSender.send(message);

            logger.info(
                    "Notification email sent to {}",
                    user.getEmail()
            );

            return true;

        } catch (Exception exception) {

            logger.error(
                    "Unable to send notification email: {}",
                    exception.getMessage()
            );

            return false;
        }
    }
}