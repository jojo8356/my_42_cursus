package fr._42.numbers.exceptions;

public final class IllegalNumberException extends RuntimeException {
    public IllegalNumberException(int number) {
        super("Primality is defined here only for integers greater than one: " + number);
    }
}
