package edu.school21.cinema.controllers;

import edu.school21.cinema.dto.RegistrationForm;
import edu.school21.cinema.exceptions.DuplicateEmailException;
import edu.school21.cinema.exceptions.EmailDeliveryException;
import edu.school21.cinema.services.CinemaUserDetails;
import edu.school21.cinema.services.RegistrationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import javax.validation.Valid;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Controller
public class AuthenticationController {
    private final RegistrationService registrations;
    private final MessageSource messages;
    private final boolean emailConfirmationEnabled;

    public AuthenticationController(
            RegistrationService registrations,
            MessageSource messages,
            @Value("${cinema.features.email-confirmation:false}") boolean emailConfirmationEnabled) {
        this.registrations = registrations;
        this.messages = messages;
        this.emailConfirmationEnabled = emailConfirmationEnabled;
    }

    @GetMapping("/signIn")
    public String signIn(Authentication authentication,
                         @RequestParam(value = "error", required = false) String error,
                         @RequestParam(value = "logout", required = false) String logout,
                         @RequestParam(value = "registered", required = false) String registered,
                         @RequestParam(value = "confirmed", required = false) String confirmed,
                         Model model) {
        if (isAuthenticated(authentication)) {
            return homeFor(authentication);
        }
        model.addAttribute("loginError", error != null);
        model.addAttribute("loggedOut", logout != null);
        model.addAttribute("registrationComplete", registered != null);
        model.addAttribute("accountConfirmed", confirmed != null);
        return "auth/signIn";
    }

    @GetMapping("/signUp")
    public String signUp(Authentication authentication,
                         @RequestParam(value = "checkEmail", required = false) String checkEmail,
                         Model model) {
        if (isAuthenticated(authentication)) {
            return homeFor(authentication);
        }
        if (!model.containsAttribute("registrationForm")) {
            model.addAttribute("registrationForm", new RegistrationForm());
        }
        model.addAttribute("fieldErrors", new HashMap<String, String>());
        model.addAttribute("checkEmail", checkEmail != null);
        model.addAttribute("emailConfirmationEnabled", emailConfirmationEnabled);
        return "auth/signUp";
    }

    @PostMapping("/signUp")
    public String register(@Valid @ModelAttribute("registrationForm") RegistrationForm form,
                           BindingResult result,
                           Authentication authentication,
                           Model model,
                           Locale locale) {
        if (isAuthenticated(authentication)) {
            return homeFor(authentication);
        }
        model.addAttribute("emailConfirmationEnabled", emailConfirmationEnabled);
        model.addAttribute("checkEmail", false);
        if (result.hasErrors()) {
            addValidationErrors(result, model);
            return "auth/signUp";
        }
        try {
            boolean confirmationRequired = registrations.register(form, locale);
            if (confirmationRequired) {
                return "redirect:/signUp?checkEmail";
            }
            return "redirect:/signIn?registered";
        } catch (DuplicateEmailException exception) {
            model.addAttribute("fieldErrors", new HashMap<String, String>());
            model.addAttribute("formError", messages.getMessage("errors.email.duplicate", null, locale));
            return "auth/signUp";
        } catch (EmailDeliveryException exception) {
            model.addAttribute("fieldErrors", new HashMap<String, String>());
            model.addAttribute("formError", messages.getMessage("errors.mail.delivery", null, locale));
            return "auth/signUp";
        }
    }

    private static void addValidationErrors(BindingResult result, Model model) {
        Map<String, String> fieldErrors = new HashMap<String, String>();
        String globalError = null;
        for (ObjectError error : result.getAllErrors()) {
            if (error instanceof FieldError) {
                FieldError fieldError = (FieldError) error;
                if (!fieldErrors.containsKey(fieldError.getField())) {
                    fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
                }
            } else if (globalError == null) {
                globalError = error.getDefaultMessage();
            }
        }
        model.addAttribute("fieldErrors", fieldErrors);
        if (globalError != null) {
            model.addAttribute("formError", globalError);
        }
    }

    private static boolean isAuthenticated(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private static String homeFor(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof CinemaUserDetails && ((CinemaUserDetails) principal).isAdministrator()) {
            return "redirect:/admin/panel/halls";
        }
        return "redirect:/profile";
    }
}
