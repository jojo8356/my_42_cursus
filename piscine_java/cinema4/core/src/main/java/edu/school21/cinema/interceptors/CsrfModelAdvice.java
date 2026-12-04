package edu.school21.cinema.interceptors;

import edu.school21.cinema.exceptions.ResourceNotFoundException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.services.CsrfTokenService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;

@ControllerAdvice
public class CsrfModelAdvice {
    private final CsrfTokenService csrfTokens;

    public CsrfModelAdvice(CsrfTokenService csrfTokens) {
        this.csrfTokens = csrfTokens;
    }

    @ModelAttribute("csrfToken")
    public String csrfToken(HttpServletRequest request) {
        return csrfTokens.token(request);
    }

    @ModelAttribute("contextPath")
    public String contextPath(HttpServletRequest request) {
        return request.getContextPath();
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
                "The uploaded file is larger than the 5 MiB limit.", request);
    }

    private static ModelAndView error(HttpStatus status, String message, HttpServletRequest request) {
        ModelAndView view = new ModelAndView("error");
        view.setStatus(status);
        view.addObject("statusCode", status.value());
        view.addObject("errorMessage", message);
        view.addObject("contextPath", request.getContextPath());
        return view;
    }
}
