package edu.school21.cinema.servlets;

import edu.school21.cinema.models.User;
import edu.school21.cinema.services.ImageStorage;
import edu.school21.cinema.services.ImageUploadService;
import java.io.IOException;
import java.io.InputStream;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.http.Part;
import org.springframework.context.ApplicationContext;

@WebServlet(name = "ImageUploadServlet", urlPatterns = "/images")
@MultipartConfig(fileSizeThreshold = 0,
        maxFileSize = ImageStorage.MAX_UPLOAD_BYTES,
        maxRequestSize = ImageStorage.MAX_UPLOAD_BYTES + 65536L)
public final class ImageUploadServlet extends AbstractSpringServlet {
    private static final long serialVersionUID = 1L;

    private ImageUploadService imageUploadService;

    @Override
    protected void initialize(ApplicationContext context) {
        imageUploadService = context.getBean(ImageUploadService.class);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object sessionUser = session == null ? null
                : session.getAttribute(User.SESSION_ATTRIBUTE);
        if (!(sessionUser instanceof User)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            Part imagePart = request.getPart("image");
            if (imagePart == null || imagePart.getSize() == 0) {
                redirectWithError(request, response, "invalid");
                return;
            }
            try (InputStream input = imagePart.getInputStream()) {
                imageUploadService.upload((User) sessionUser,
                        imagePart.getSubmittedFileName(), input);
            }
            response.sendRedirect(response.encodeRedirectURL(
                    request.getContextPath() + "/profile"));
        } catch (IllegalArgumentException exception) {
            redirectWithError(request, response, "invalid");
        } catch (IllegalStateException exception) {
            response.sendError(413, "Image upload exceeds the configured size limit.");
        }
    }

    private static void redirectWithError(HttpServletRequest request,
                                          HttpServletResponse response,
                                          String error) throws IOException {
        response.sendRedirect(response.encodeRedirectURL(
                request.getContextPath() + "/profile?uploadError=" + error));
    }
}
