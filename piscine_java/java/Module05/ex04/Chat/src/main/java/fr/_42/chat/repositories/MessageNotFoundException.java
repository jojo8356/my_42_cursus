package fr._42.chat.repositories;

public final class MessageNotFoundException extends RuntimeException {
    public MessageNotFoundException(Long id) {
        super("Message with id " + id + " was not found");
    }
}
