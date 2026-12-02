package fr._42.sockets.models;

public record RoomMessage(Long id, Long roomId, Long senderId, String senderName,
                          String text, String sentAt) {
}
