package edu.school21.cinema.repositories;

import edu.school21.cinema.models.Hall;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface HallRepository extends JpaRepository<Hall, Long> {
    @Query("select h from Hall h where lower(h.name) = lower(:name)")
    Hall findByName(@Param("name") String name);

    @Query("select h from Hall h order by h.id")
    List<Hall> findAll();

    default Hall findById(long id) {
        return findById(Long.valueOf(id)).orElse(null);
    }
}
