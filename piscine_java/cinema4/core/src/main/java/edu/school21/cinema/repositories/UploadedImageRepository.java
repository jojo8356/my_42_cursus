package edu.school21.cinema.repositories;

import edu.school21.cinema.models.UploadedImage;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

@Repository
public class UploadedImageRepository {
    @PersistenceContext
    private EntityManager entityManager;

    public UploadedImage save(UploadedImage image) {
        entityManager.persist(image);
        entityManager.flush();
        return image;
    }

    public UploadedImage findByStoredFilename(String filename) {
        List<UploadedImage> results = entityManager.createQuery(
                        "SELECT i FROM UploadedImage i WHERE i.storedFilename = :filename", UploadedImage.class)
                .setParameter("filename", filename)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    public List<UploadedImage> findLatestForBrowser(String browserId, int limit) {
        return entityManager.createQuery(
                        "SELECT i FROM UploadedImage i WHERE i.browserId = :browserId "
                                + "ORDER BY i.createdAt DESC, i.id DESC", UploadedImage.class)
                .setParameter("browserId", browserId)
                .setMaxResults(limit)
                .getResultList();
    }
}
