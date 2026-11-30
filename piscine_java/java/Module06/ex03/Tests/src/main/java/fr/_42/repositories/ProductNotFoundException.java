package fr._42.repositories;

public final class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(Long id) {
        super("Product with id " + id + " does not exist");
    }
}
