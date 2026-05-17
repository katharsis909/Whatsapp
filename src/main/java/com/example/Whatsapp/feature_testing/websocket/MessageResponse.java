package com.example.Whatsapp.feature_testing.websocket;

public record MessageResponse(
        Long messageId,
        Long chatId,
        Long senderId,
        String text,
        String clientMessageId,
        String mediaUrl,
        String mediaType,
        Long mediaSizeBytes,
        String timestamp) {
}
