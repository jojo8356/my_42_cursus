package fr._42.classes;

import java.util.StringJoiner;

public final class Car {
    private String model;
    private Long mileage;
    private Boolean electric;

    public Car() {
        this("Unknown", 0L, false);
    }

    public Car(String model, Long mileage, Boolean electric) {
        this.model = model;
        this.mileage = mileage;
        this.electric = electric;
    }

    public Long drive(Long kilometres) {
        if (kilometres == null || kilometres < 0) {
            throw new IllegalArgumentException("Distance must be non-negative");
        }
        mileage = Math.addExact(mileage == null ? 0L : mileage, kilometres);
        return mileage;
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", "Car[", "]")
                .add("model='" + model + "'")
                .add("mileage=" + mileage)
                .add("electric=" + electric)
                .toString();
    }
}
