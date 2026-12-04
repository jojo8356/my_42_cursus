package edu.school21.cinema.repositories;

import edu.school21.cinema.models.CinemaSession;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class CinemaSessionRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public CinemaSession save(CinemaSession session) {
        if (session.getId() == null) {
            entityManager.persist(session);
            entityManager.flush();
            return session;
        }
        CinemaSession merged = entityManager.merge(session);
        entityManager.flush();
        return merged;
    }

    public CinemaSession findById(long id) {
        List<CinemaSession> results = entityManager.createQuery(
                        "SELECT s FROM CinemaSession s JOIN FETCH s.film JOIN FETCH s.hall WHERE s.id = :id",
                        CinemaSession.class)
                .setParameter("id", id)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    public List<CinemaSession> findAll() {
        return entityManager.createQuery(
                        "SELECT s FROM CinemaSession s JOIN FETCH s.film JOIN FETCH s.hall "
                                + "ORDER BY s.startsAt, s.id", CinemaSession.class)
                .getResultList();
    }

    public List<CinemaSession> findByFilmName(String filmName) {
        String escaped = filmName.replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return entityManager.createQuery(
                        "SELECT s FROM CinemaSession s JOIN FETCH s.film JOIN FETCH s.hall "
                                + "WHERE LOWER(s.film.name) LIKE LOWER(:pattern) ESCAPE '!' "
                                + "ORDER BY s.startsAt, s.id", CinemaSession.class)
                .setParameter("pattern", "%" + escaped + "%")
                .setMaxResults(100)
                .getResultList();
    }

    public boolean existsAtHall(long hallId, LocalDateTime startsAt) {
        Long count = entityManager.createQuery(
                        "SELECT COUNT(s) FROM CinemaSession s "
                                + "WHERE s.hall.id = :hallId AND s.startsAt = :startsAt", Long.class)
                .setParameter("hallId", hallId)
                .setParameter("startsAt", startsAt)
                .getSingleResult();
        return count != null && count.longValue() > 0L;
    }
}
