package edu.school21.cinema.repositories;

import edu.school21.cinema.models.VisitorEvent;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

@Repository
public class VisitorEventRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public VisitorEvent save(VisitorEvent event) {
        entityManager.persist(event);
        entityManager.flush();
        return event;
    }

    public List<VisitorEvent> findAllForFilm(long filmId) {
        return entityManager.createQuery(
                        "SELECT e FROM VisitorEvent e JOIN FETCH e.film WHERE e.film.id = :filmId "
                                + "ORDER BY e.visitedAt DESC, e.id DESC", VisitorEvent.class)
                .setParameter("filmId", filmId)
                .getResultList();
    }
}
