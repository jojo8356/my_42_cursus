package fr._42.quarkus.q01;

public class CustomException extends RuntimeException {
    private final String code;

    public CustomException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() { return code; }
}
