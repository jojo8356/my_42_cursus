package fr._42.quarkus.q01;

import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class EmailValidator {
    public boolean verifyEmailAddress(String email) {
        if (email == null) return false;
        int separator = email.indexOf('@');
        if (separator <= 0 || separator != email.lastIndexOf('@') || separator == email.length() - 1) {
            return false;
        }
        String local = email.substring(0, separator);
        String domain = email.substring(separator + 1);
        int dot = domain.indexOf('.');
        return !local.isBlank() && dot > 0 && dot < domain.length() - 1
                && !domain.contains(" ");
    }

    public String extractDomain(String email) {
        if (!verifyEmailAddress(email)) {
            throw new IllegalArgumentException("Invalid email address");
        }
        return email.substring(email.indexOf('@') + 1);
    }
}
