package edu.school21.cinema.repositories;

import edu.school21.cinema.models.ChatMessage;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    @EntityGraph(attributePaths = "film")
    @Query("select m from ChatMessage m where m.film.id = :filmId order by m.createdAt desc, m.id desc")
    List<ChatMessage> findLatestForFilm(@Param("filmId") long filmId, Pageable pageRequest);

    @Modifying
    @Query("delete from ChatMessage m where m.film.id = :filmId and m.id not in :retainedIds")
    int deleteOlderThanRetained(@Param("filmId") long filmId, @Param("retainedIds") List<Long> retainedIds);

    @Modifying
    @Query("delete from ChatMessage m where m.film.id = :filmId")
    int deleteAllForFilm(@Param("filmId") long filmId);

    @Query("select count(m) from ChatMessage m where m.film.id = :filmId")
    long countForFilm(@Param("filmId") long filmId);

    default List<ChatMessage> findLatestForFilm(long filmId, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("Message limit must not be negative.");
        }
        if (limit == 0) {
            return java.util.Collections.emptyList();
        }
        List<ChatMessage> latest = findLatestForFilm(filmId, PageRequest.of(0, limit));
        java.util.Collections.reverse(latest);
        return latest;
    }

    default void retainLatestForFilm(long filmId, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("Message retention limit must not be negative.");
        }
        if (limit == 0) {
            deleteAllForFilm(filmId);
            return;
        }
        List<ChatMessage> latest = findLatestForFilm(filmId, PageRequest.of(0, limit));
        if (latest.isEmpty()) {
            return;
        }
        java.util.List<Long> retainedIds = new java.util.ArrayList<Long>(latest.size());
        for (ChatMessage message : latest) {
            retainedIds.add(message.getId());
        }
        deleteOlderThanRetained(filmId, retainedIds);
    }
}
