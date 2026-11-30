package fr._42.sockets.models;

import java.time.LocalDateTime;

public record Message(Long id, Long senderId, String senderName, String text,
                      LocalDateTime sentAt) {
}
