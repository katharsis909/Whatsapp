package com.example.Whatsapp.feature_testing.websocket;

public record NewMessageEventResponse(
        String type,
        Long chatId,
        Long messageId,
        Long senderId,
        String text,
        String clientMessageId,
        String mediaUrl,
        String mediaType,
        Long mediaSizeBytes,
        String timestamp) {
}
