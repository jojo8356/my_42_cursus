package edu.school21.cinema.interceptors;

import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import javax.servlet.http.HttpServletRequest;
import java.util.Locale;

@ControllerAdvice
public class CinemaModelAdvice {
    @ModelAttribute("csrfToken")
    public String csrfToken(HttpServletRequest request) {
        Object value = request.getAttribute(CsrfToken.class.getName());
        if (!(value instanceof CsrfToken)) {
            value = request.getAttribute("_csrf");
        }
        return value instanceof CsrfToken ? ((CsrfToken) value).getToken() : "";
    }

    @ModelAttribute("contextPath")
    public String contextPath(HttpServletRequest request) {
        return request.getContextPath();
    }

    @ModelAttribute("currentLanguage")
    public String currentLanguage() {
        Locale locale = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        return locale == null ? "en" : locale.getLanguage();
    }

    @ExceptionHandler(ValidationException.class)
    public ModelAndView validationError(ValidationException exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView notFound(ResourceNotFoundException exception, HttpServletRequest request) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView uploadTooLarge(HttpServletRequest request) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE,
                "The uploaded file is larger than the configured size limit.", request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ModelAndView invalidArgument(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "One or more submitted values are invalid.", request);
    }

    private static ModelAndView error(HttpStatus status, String message, HttpServletRequest request) {
        ModelAndView view = new ModelAndView("error");
        view.setStatus(status);
        view.addObject("statusCode", status.value());
        view.addObject("errorMessage", message == null ? "The request could not be completed." : message);
        view.addObject("contextPath", request.getContextPath());
        view.addObject("csrfToken", "");
        return view;
    }
}
