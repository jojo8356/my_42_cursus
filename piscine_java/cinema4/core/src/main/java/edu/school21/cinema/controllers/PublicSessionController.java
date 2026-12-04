package edu.school21.cinema.controllers;

import edu.school21.cinema.dto.SessionSearchResponse;
import edu.school21.cinema.models.CinemaSession;
import edu.school21.cinema.services.CinemaSessionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class PublicSessionController {
    private final CinemaSessionService sessions;

    public PublicSessionController(CinemaSessionService sessions) {
        this.sessions = sessions;
    }

    @GetMapping("/")
    public String home(RedirectAttributes redirectAttributes) {
        return "redirect:/sessions";
    }

    @GetMapping("/sessions")
    public String sessions(Model model) {
        model.addAttribute("sessions", sessions.findAll());
        return "public/sessions";
    }

    @GetMapping(value = "/sessions/search", produces = "application/json")
    @ResponseBody
    public SessionSearchResponse search(@RequestParam(value = "filmName", defaultValue = "") String filmName) {
        List<CinemaSession> result = sessions.search(filmName);
        return new SessionSearchResponse(result);
    }

    @GetMapping("/sessions/{sessionId}")
    public String detail(@PathVariable("sessionId") long sessionId, Model model) {
        model.addAttribute("session", sessions.findById(sessionId));
        return "public/session-detail";
    }
}
