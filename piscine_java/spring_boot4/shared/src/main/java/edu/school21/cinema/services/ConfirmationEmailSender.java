package edu.school21.cinema.services;

import java.util.Locale;

public interface ConfirmationEmailSender {
    void send(String recipient, String token, Locale locale);
}
