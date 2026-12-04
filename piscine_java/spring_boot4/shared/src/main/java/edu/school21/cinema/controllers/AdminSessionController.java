package edu.school21.cinema.controllers;

import edu.school21.cinema.services.CinemaSessionService;
import edu.school21.cinema.services.FilmService;
import edu.school21.cinema.services.HallService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

@Controller
public class AdminSessionController {
    private final CinemaSessionService sessions;
    private final FilmService films;
    private final HallService halls;

    public AdminSessionController(CinemaSessionService sessions, FilmService films, HallService halls) {
        this.sessions = sessions;
        this.films = films;
        this.halls = halls;
    }

    @GetMapping("/admin/panel/sessions")
    public String list(Model model) {
        model.addAttribute("sessions", sessions.findAll());
        model.addAttribute("films", films.findAll());
        model.addAttribute("halls", halls.findAll());
        return "admin/sessions";
    }

    @PostMapping("/admin/panel/sessions")
    public String create(@RequestParam("filmId") long filmId,
                         @RequestParam("hallId") long hallId,
                         @RequestParam("dateTime") String dateTime,
                         @RequestParam("ticketPrice") BigDecimal ticketPrice,
                         RedirectAttributes redirectAttributes) {
        LocalDateTime startsAt;
        try {
            startsAt = LocalDateTime.parse(dateTime);
        } catch (DateTimeParseException exception) {
            throw new edu.school21.cinema.exceptions.ValidationException(
                    "Enter the screening time in the provided date/time field.");
        }
        sessions.create(filmId, hallId, startsAt, ticketPrice);
        return "redirect:/admin/panel/sessions";
    }
}
