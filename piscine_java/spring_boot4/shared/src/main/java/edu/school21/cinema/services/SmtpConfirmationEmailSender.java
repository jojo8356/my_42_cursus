package edu.school21.cinema.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class SmtpConfirmationEmailSender implements ConfirmationEmailSender {
    private final JavaMailSender mailSender;
    private final MessageSource messageSource;
    private final String fromAddress;
    private final String publicBaseUrl;

    public SmtpConfirmationEmailSender(
            JavaMailSender mailSender,
            MessageSource messageSource,
            @Value("${cinema.mail.from:noreply@cinema.local}") String fromAddress,
            @Value("${cinema.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.mailSender = mailSender;
        this.messageSource = messageSource;
        this.fromAddress = fromAddress;
        this.publicBaseUrl = trimTrailingSlashes(publicBaseUrl);
    }

    @Override
    public void send(String recipient, String token, Locale locale) {
        String confirmationUrl = publicBaseUrl + "/confirm/" + token;
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(messageSource.getMessage("mail.confirm.subject", null, locale));
        message.setText(messageSource.getMessage("mail.confirm.body", new Object[]{confirmationUrl}, locale));
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new edu.school21.cinema.exceptions.EmailDeliveryException(exception);
        }
    }

    private static String trimTrailingSlashes(String value) {
        String normalized = value == null ? "" : value.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        if (!(normalized.startsWith("https://") || normalized.startsWith("http://"))) {
            throw new IllegalArgumentException("The public base URL must use HTTP or HTTPS.");
        }
        return normalized;
    }
}
