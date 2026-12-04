package edu.school21.cinema.repositories;

import edu.school21.cinema.models.UploadedImage;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UploadedImageRepository extends JpaRepository<UploadedImage, Long> {
    UploadedImage findByStoredFilename(String filename);

    @Query("select i from UploadedImage i where i.browserId = :browserId order by i.createdAt desc, i.id desc")
    List<UploadedImage> findLatestForBrowser(@Param("browserId") String browserId, Pageable pageRequest);

    default List<UploadedImage> findLatestForBrowser(String browserId, int limit) {
        if (limit < 0) {
            throw new IllegalArgumentException("Image history limit must not be negative.");
        }
        if (limit == 0) {
            return java.util.Collections.emptyList();
        }
        return findLatestForBrowser(browserId, PageRequest.of(0, limit));
    }
}
