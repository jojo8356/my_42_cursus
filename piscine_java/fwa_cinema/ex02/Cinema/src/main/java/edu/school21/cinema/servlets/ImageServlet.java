package edu.school21.cinema.servlets;

import edu.school21.cinema.models.UploadedImage;
import edu.school21.cinema.models.User;
import edu.school21.cinema.services.ImageUploadService;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.springframework.context.ApplicationContext;

@WebServlet(name = "ImageServlet", urlPatterns = "/images/*")
public final class ImageServlet extends AbstractSpringServlet {
    private static final long serialVersionUID = 1L;

    private ImageUploadService imageUploadService;

    @Override
    protected void initialize(ApplicationContext context) {
        imageUploadService = context.getBean(ImageUploadService.class);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null : session.getAttribute(User.SESSION_ATTRIBUTE);
        String pathInfo = request.getPathInfo();
        if (!(sessionUser instanceof User) || pathInfo == null || pathInfo.length() < 2
                || pathInfo.indexOf('/', 1) >= 0) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        User user = (User) sessionUser;
        String storedName = pathInfo.substring(1);
        UploadedImage image = imageUploadService.findByStoredNameForUser(
                storedName, user.getId());
        if (image == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Path path;
        try {
            path = imageUploadService.resolveStoredPath(image.getStoredName());
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String contentType = image.getStoredName().endsWith(".png")
                ? "image/png" : "image/jpeg";
        response.setContentType(contentType);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Disposition",
                "inline; filename=\"" + image.getStoredName() + "\"");
        response.setHeader("Cache-Control", "private, no-store");
        response.setContentLengthLong(Files.size(path));
        try (InputStream input = Files.newInputStream(path);
             OutputStream output = response.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
            }
        }
    }
}
