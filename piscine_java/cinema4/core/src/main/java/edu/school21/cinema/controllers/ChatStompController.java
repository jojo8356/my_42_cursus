package edu.school21.cinema.controllers;

import edu.school21.cinema.dto.ChatMessageCommand;
import edu.school21.cinema.dto.ChatMessageView;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.services.BrowserIdentityService;
import edu.school21.cinema.services.ChatService;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.util.Map;

@Controller
public class ChatStompController {
    private final ChatService chatService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatStompController(ChatService chatService, SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.messagingTemplate = messagingTemplate;
    }

    @MessageMapping("/films/{filmId}/chat/send")
    public void send(@DestinationVariable("filmId") long filmId,
                     ChatMessageCommand command,
                     @Header(SimpMessageHeaderAccessor.SESSION_ATTRIBUTES) Map<String, Object> sessionAttributes) {
        Object identity = sessionAttributes == null
                ? null : sessionAttributes.get(BrowserIdentityService.REQUEST_ATTRIBUTE);
        if (!(identity instanceof String)) {
            throw new ValidationException("The browser identity is missing from this WebSocket session.");
        }
        ChatMessageView message = chatService.send(filmId, (String) identity,
                command == null ? null : command.getContent());
        messagingTemplate.convertAndSend("/films/" + filmId + "/chat/messages", message);
    }
}
