package com.spendwise.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** Sends plain-text emails through the SMTP server configured with the MAIL_* environment variables. */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender mailSender;
    private final String from;

    public EmailService(JavaMailSender mailSender, @Value("${app.mail.from:}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    /** @return true if the email was handed to the mail server, false if email is not configured. */
    public boolean send(String to, String subject, String text) {
        if (from == null || from.isBlank()) {
            log.warn("Email is not configured (MAIL_USERNAME is empty), skipping email to {}", to);
            return false;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message); // throws MailException if the SMTP server refuses
        return true;
    }
}
