package edu.school21.cinema.repositories;

import edu.school21.cinema.models.Hall;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

@Repository
public class HallRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public Hall save(Hall hall) {
        if (hall.getId() == null) {
            entityManager.persist(hall);
            entityManager.flush();
            return hall;
        }
        Hall merged = entityManager.merge(hall);
        entityManager.flush();
        return merged;
    }

    public Hall findById(long id) {
        return entityManager.find(Hall.class, id);
    }

    public Hall findByName(String name) {
        List<Hall> results = entityManager.createQuery(
                        "SELECT h FROM Hall h WHERE LOWER(h.name) = LOWER(:name)", Hall.class)
                .setParameter("name", name)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    public List<Hall> findAll() {
        return entityManager.createQuery("SELECT h FROM Hall h ORDER BY h.id", Hall.class)
                .getResultList();
    }
}
