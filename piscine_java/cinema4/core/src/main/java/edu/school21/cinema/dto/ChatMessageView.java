package edu.school21.cinema.dto;

import edu.school21.cinema.models.ChatMessage;

import java.time.format.DateTimeFormatter;

public class ChatMessageView {
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private final long id;
    private final String author;
    private final String content;
    private final String dateTime;

    public ChatMessageView(ChatMessage message) {
        this.id = message.getId() == null ? 0L : message.getId().longValue();
        this.author = "Visitor " + message.getBrowserId().substring(0, 8);
        this.content = message.getContent();
        this.dateTime = DATE_TIME_FORMAT.format(message.getCreatedAt());
    }

    public long getId() {
        return id;
    }

    public String getAuthor() {
        return author;
    }

    public String getContent() {
        return content;
    }

    public String getDateTime() {
        return dateTime;
    }
}
