package edu.school21.cinema.repositories;

import edu.school21.cinema.models.Film;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FilmRepository extends JpaRepository<Film, Long> {
    @Query("select f from Film f where lower(f.name) = lower(:name) and f.releaseYear = :releaseYear")
    Film findByNameAndYear(@Param("name") String name, @Param("releaseYear") int releaseYear);

    @Query("select f from Film f order by f.name, f.releaseYear")
    List<Film> findAll();

    default Film findById(long id) {
        return findById(Long.valueOf(id)).orElse(null);
    }
}
