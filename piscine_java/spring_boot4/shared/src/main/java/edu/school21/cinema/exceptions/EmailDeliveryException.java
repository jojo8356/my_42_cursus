package edu.school21.cinema.exceptions;

public class EmailDeliveryException extends RuntimeException {
    public EmailDeliveryException(Throwable cause) {
        super("The confirmation email could not be delivered.", cause);
    }
}
