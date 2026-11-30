package fr._42.quarkus.q01;

public class NotFoundBusinessException extends RuntimeException {
    public NotFoundBusinessException(String message) {
        super(message);
    }
}
