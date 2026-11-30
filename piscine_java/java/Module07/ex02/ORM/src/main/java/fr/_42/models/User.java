package fr._42.models;

import fr._42.annotations.OrmColumn;
import fr._42.annotations.OrmColumnId;
import fr._42.annotations.OrmEntity;

@OrmEntity(table = "simple_user")
public final class User {
    @OrmColumnId
    private Long id;

    @OrmColumn(name = "first_name", length = 80)
    private String firstName;

    @OrmColumn(name = "last_name", length = 80)
    private String lastName;

    @OrmColumn(name = "age")
    private Integer age;

    @OrmColumn(name = "rating")
    private Double rating;

    @OrmColumn(name = "active")
    private Boolean active;

    public User() {
    }

    public User(Long id, String firstName, String lastName, Integer age,
                Double rating, Boolean active) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.age = age;
        this.rating = rating;
        this.active = active;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    @Override
    public String toString() {
        return "User{id=" + id + ", firstName='" + firstName + "', lastName='"
                + lastName + "', age=" + age + ", rating=" + rating
                + ", active=" + active + "}";
    }
}
