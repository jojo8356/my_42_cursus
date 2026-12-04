package edu.school21.cinema.exceptions;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("An account with this email address already exists.");
    }
}
