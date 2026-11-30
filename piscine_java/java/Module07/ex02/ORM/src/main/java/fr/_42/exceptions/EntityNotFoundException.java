package fr._42.exceptions;

public final class EntityNotFoundException extends RuntimeException {
    public EntityNotFoundException(Class<?> type, Long id) {
        super(type.getSimpleName() + " with id " + id + " was not found");
    }
}
