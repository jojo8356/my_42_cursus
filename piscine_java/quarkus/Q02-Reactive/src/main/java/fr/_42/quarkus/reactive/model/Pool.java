package fr._42.quarkus.reactive.model;

public class Pool {
    public Integer id;
    public String name;
    public String city;
    public Integer capacity;
    public Boolean open;
    public Integer booked;
    public String owner;

    public Pool() {
    }

    public Pool(Integer id, String name, String city, Integer capacity,
                Boolean open, Integer booked, String owner) {
        this.id = id;
        this.name = name;
        this.city = city;
        this.capacity = capacity;
        this.open = open;
        this.booked = booked;
        this.owner = owner;
    }
}
