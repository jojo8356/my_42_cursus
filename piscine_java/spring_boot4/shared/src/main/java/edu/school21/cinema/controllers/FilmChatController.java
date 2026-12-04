package edu.school21.cinema.controllers;

import edu.school21.cinema.services.BrowserIdentityService;
import edu.school21.cinema.services.CinemaUserDetails;
import edu.school21.cinema.services.ChatService;
import edu.school21.cinema.services.FilmService;
import edu.school21.cinema.services.UploadedImageService;
import edu.school21.cinema.services.VisitorEventService;
import edu.school21.cinema.dto.ChatMessageView;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.ResponseBody;
import javax.servlet.http.HttpServletRequest;

import java.util.List;

@Controller
public class FilmChatController {
    private final FilmService films;
    private final ChatService chat;
    private final VisitorEventService visitorEvents;
    private final UploadedImageService images;

    public FilmChatController(FilmService films, ChatService chat,
                              VisitorEventService visitorEvents, UploadedImageService images) {
        this.films = films;
        this.chat = chat;
        this.visitorEvents = visitorEvents;
        this.images = images;
    }

    @GetMapping("/films/{filmId}/chat")
    public String chat(@PathVariable("filmId") long filmId,
                       @RequestAttribute(BrowserIdentityService.REQUEST_ATTRIBUTE) String browserId,
                       @org.springframework.security.core.annotation.AuthenticationPrincipal CinemaUserDetails user,
                       HttpServletRequest request,
                       Model model) {
        visitorEvents.recordChatVisit(filmId, browserId, request.getRemoteAddr());
        model.addAttribute("film", films.findById(filmId));
        model.addAttribute("chatMessages", chat.latest(filmId));
        model.addAttribute("visitorEvents", visitorEvents.history(filmId));
        model.addAttribute("uploadedImages", images.latestForBrowser(browserId));
        model.addAttribute("filmId", filmId);
        model.addAttribute("browserId", browserId);
        model.addAttribute("canViewVisitorIps", user != null && user.isAdministrator());
        return "public/chat";
    }

    @GetMapping(value = "/films/{filmId}/chat/messages", produces = "application/json")
    @ResponseBody
    public List<ChatMessageView> messages(@PathVariable("filmId") long filmId) {
        return chat.latest(filmId);
    }
}
