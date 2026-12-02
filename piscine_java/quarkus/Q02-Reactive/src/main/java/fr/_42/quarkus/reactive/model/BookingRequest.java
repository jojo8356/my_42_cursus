package fr._42.quarkus.reactive.model;

public class BookingRequest {
    public String email;

    public BookingRequest() {
    }

    public BookingRequest(String email) {
        this.email = email;
    }
}
