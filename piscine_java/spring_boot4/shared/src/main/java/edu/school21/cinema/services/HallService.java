package edu.school21.cinema.services;

import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.Hall;
import edu.school21.cinema.repositories.HallRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class HallService {
    private final HallRepository halls;

    public HallService(HallRepository halls) {
        this.halls = halls;
    }

    @Transactional(readOnly = true)
    public List<Hall> findAll() {
        return halls.findAll();
    }

    @Transactional
    public Hall create(String submittedName, int seatCount) {
        String name = submittedName == null ? "" : submittedName.trim();
        if (name.isEmpty() || name.length() > 80) {
            throw new ValidationException("Enter a hall name between 1 and 80 characters.");
        }
        if (seatCount < 1 || seatCount > 10000) {
            throw new ValidationException("The number of seats must be between 1 and 10,000.");
        }
        if (halls.findByName(name) != null) {
            throw new ValidationException("A hall with this name already exists.");
        }
        return halls.save(new Hall(name, seatCount));
    }
}
