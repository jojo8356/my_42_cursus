package edu.school21.cinema.controllers;

import edu.school21.cinema.services.HallService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AdminHallController {
    private final HallService halls;

    public AdminHallController(HallService halls) {
        this.halls = halls;
    }

    @GetMapping("/admin/panel/halls")
    public String list(Model model) {
        model.addAttribute("halls", halls.findAll());
        return "admin/halls";
    }

    @PostMapping("/admin/panel/halls")
    public String create(@RequestParam("name") String name,
                         @RequestParam("seatCount") int seatCount,
                         RedirectAttributes redirectAttributes) {
        halls.create(name, seatCount);
        return "redirect:/admin/panel/halls";
    }
}
