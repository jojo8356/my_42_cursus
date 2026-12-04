package edu.school21.cinema.controllers;

import edu.school21.cinema.services.FilmService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Controller
public class AdminFilmController {
    private final FilmService films;

    public AdminFilmController(FilmService films) {
        this.films = films;
    }

    @GetMapping("/admin/panel/films")
    public String list(Model model) {
        model.addAttribute("films", films.findAll());
        model.addAttribute("currentYear", java.time.Year.now().getValue());
        return "admin/films";
    }

    @PostMapping("/admin/panel/films")
    public String create(@RequestParam("name") String name,
                         @RequestParam("releaseYear") int releaseYear,
                         @RequestParam("ageRestriction") int ageRestriction,
                         @RequestParam("description") String description,
                         @RequestParam(value = "poster", required = false) MultipartFile poster,
                         RedirectAttributes redirectAttributes) throws IOException {
        byte[] posterBytes = poster == null || poster.isEmpty() ? null : poster.getBytes();
        films.create(name, releaseYear, ageRestriction, description,
                posterBytes, poster == null ? null : poster.getOriginalFilename());
        return "redirect:/admin/panel/films";
    }
}
