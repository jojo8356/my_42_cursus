package edu.school21.cinema.repositories;

import edu.school21.cinema.models.ChatMessage;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Repository
public class ChatMessageRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public ChatMessage save(ChatMessage message) {
        entityManager.persist(message);
        entityManager.flush();
        return message;
    }

    public List<ChatMessage> findLatestForFilm(long filmId, int limit) {
        List<ChatMessage> results = entityManager.createQuery(
                        "SELECT m FROM ChatMessage m JOIN FETCH m.film WHERE m.film.id = :filmId "
                                + "ORDER BY m.createdAt DESC, m.id DESC", ChatMessage.class)
                .setParameter("filmId", filmId)
                .setMaxResults(limit)
                .getResultList();
        Collections.reverse(results);
        return results;
    }

    public void retainLatestForFilm(long filmId, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("Message retention limit must not be negative.");
        }
        if (limit == 0) {
            entityManager.createQuery("DELETE FROM ChatMessage m WHERE m.film.id = :filmId")
                    .setParameter("filmId", filmId)
                    .executeUpdate();
            return;
        }
        List<ChatMessage> latest = entityManager.createQuery(
                        "SELECT m FROM ChatMessage m WHERE m.film.id = :filmId "
                                + "ORDER BY m.createdAt DESC, m.id DESC", ChatMessage.class)
                .setParameter("filmId", filmId)
                .setMaxResults(limit)
                .getResultList();
        if (latest.isEmpty()) {
            return;
        }
        List<Long> retainedIds = new ArrayList<Long>(latest.size());
        for (ChatMessage message : latest) {
            retainedIds.add(message.getId());
        }
        entityManager.createQuery("DELETE FROM ChatMessage m WHERE m.film.id = :filmId "
                        + "AND m.id NOT IN (:retainedIds)")
                .setParameter("filmId", filmId)
                .setParameter("retainedIds", retainedIds)
                .executeUpdate();
    }

    public long countForFilm(long filmId) {
        return entityManager.createQuery("SELECT COUNT(m) FROM ChatMessage m WHERE m.film.id = :filmId", Long.class)
                .setParameter("filmId", filmId)
                .getSingleResult();
    }
}
