package edu.school21.cinema.controllers;

import edu.school21.cinema.services.CinemaUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ProfileController {
    @GetMapping("/profile")
    public String profile(@AuthenticationPrincipal CinemaUserDetails user, Model model) {
        if (user == null) {
            return "redirect:/signIn";
        }
        model.addAttribute("user", user);
        return "auth/profile";
    }
}
