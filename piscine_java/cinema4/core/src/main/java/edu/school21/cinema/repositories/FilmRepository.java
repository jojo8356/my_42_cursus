package edu.school21.cinema.repositories;

import edu.school21.cinema.models.Film;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

@Repository
public class FilmRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public Film save(Film film) {
        if (film.getId() == null) {
            entityManager.persist(film);
            entityManager.flush();
            return film;
        }
        Film merged = entityManager.merge(film);
        entityManager.flush();
        return merged;
    }

    public Film findById(long id) {
        return entityManager.find(Film.class, id);
    }

    public Film findByNameAndYear(String name, int releaseYear) {
        List<Film> results = entityManager.createQuery(
                        "SELECT f FROM Film f WHERE LOWER(f.name) = LOWER(:name) "
                                + "AND f.releaseYear = :releaseYear", Film.class)
                .setParameter("name", name)
                .setParameter("releaseYear", releaseYear)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    public List<Film> findAll() {
        return entityManager.createQuery("SELECT f FROM Film f ORDER BY f.name, f.releaseYear", Film.class)
                .getResultList();
    }
}
