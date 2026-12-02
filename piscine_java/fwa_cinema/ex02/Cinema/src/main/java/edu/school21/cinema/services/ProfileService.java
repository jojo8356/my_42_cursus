package edu.school21.cinema.services;

import edu.school21.cinema.models.LoginHistoryEntry;
import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.models.User;
import edu.school21.cinema.repositories.ImageRepository;
import edu.school21.cinema.repositories.LoginHistoryRepository;
import java.util.Collections;
import java.util.List;

public class ProfileService {
    private final LoginHistoryRepository loginHistoryRepository;
    private final ImageRepository imageRepository;

    public ProfileService(LoginHistoryRepository loginHistoryRepository,
                          ImageRepository imageRepository) {
        this.loginHistoryRepository = loginHistoryRepository;
        this.imageRepository = imageRepository;
    }

    public List<LoginHistoryEntry> getLoginHistory(User user) {
        if (user == null) {
            return Collections.emptyList();
        }
        return loginHistoryRepository.findByUserId(user.getId());
    }

    public List<UploadedImage> getImages(User user) {
        if (user == null) {
            return Collections.emptyList();
        }
        return imageRepository.findByUserId(user.getId());
    }
}
