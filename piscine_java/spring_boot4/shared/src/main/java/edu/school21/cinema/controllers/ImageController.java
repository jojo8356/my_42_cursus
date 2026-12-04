package edu.school21.cinema.controllers;

import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.services.BrowserIdentityService;
import edu.school21.cinema.services.FilmService;
import edu.school21.cinema.services.UploadedImageService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Controller
public class ImageController {
    private final UploadedImageService images;
    private final FilmService films;

    public ImageController(UploadedImageService images, FilmService films) {
        this.images = images;
        this.films = films;
    }

    @PostMapping("/images")
    public String upload(@RequestParam("filmId") long filmId,
                         @RequestParam("image") MultipartFile image,
                         @RequestAttribute(BrowserIdentityService.REQUEST_ATTRIBUTE) String browserId,
                         RedirectAttributes redirectAttributes)
            throws IOException {
        films.findById(filmId);
        images.upload(browserId, image == null ? null : image.getBytes(),
                image == null ? null : image.getOriginalFilename());
        return "redirect:/films/" + filmId + "/chat";
    }

    @GetMapping("/images/{filename:.+}")
    public ResponseEntity<byte[]> get(@PathVariable("filename") String filename) throws IOException {
        UploadedImage metadata = images.findByStoredFilename(filename);
        byte[] bytes;
        try {
            bytes = images.read(filename);
        } catch (java.nio.file.NoSuchFileException exception) {
            throw new ResourceNotFoundException("Image not found.");
        }
        MediaType mediaType = filename.toLowerCase(java.util.Locale.ROOT).endsWith(".png")
                ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        String displayName = metadata == null ? filename : metadata.getOriginalName();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentLength(bytes.length);
        headers.setContentDisposition(ContentDisposition.inline().filename(displayName, StandardCharsets.UTF_8).build());
        headers.set("X-Content-Type-Options", "nosniff");
        headers.setCacheControl("public, max-age=31536000, immutable");
        return new ResponseEntity<byte[]>(bytes, headers, HttpStatus.OK);
    }
}
