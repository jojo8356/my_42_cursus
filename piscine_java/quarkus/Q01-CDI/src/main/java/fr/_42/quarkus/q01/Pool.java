package fr._42.quarkus.q01;

public class Pool {
    public Integer id;
    public String name;
    public String city;

    public Pool() {
    }

    public Pool(Integer id, String name, String city) {
        this.id = id;
        this.name = name;
        this.city = city;
    }
}
