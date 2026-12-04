package edu.school21.cinema.controllers;

import edu.school21.cinema.services.ConfirmationService;
import edu.school21.cinema.services.ConfirmationTokens;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@ConditionalOnProperty(name = "cinema.features.email-confirmation", havingValue = "true")
public class ConfirmationController {
    private final ConfirmationService confirmations;

    public ConfirmationController(ConfirmationService confirmations) {
        this.confirmations = confirmations;
    }

    @GetMapping("/confirm/{token}")
    public String confirm(@PathVariable("token") String token, Model model) {
        if (ConfirmationTokens.isCanonicalUuid(token) && confirmations.confirm(token)) {
            return "redirect:/signIn?confirmed";
        }
        model.addAttribute("confirmationLinkInvalid", true);
        return "auth/confirmationResult";
    }
}
