package com.example.Whatsapp.feature_testing.websocket;

public record DeliveryEventResponse(
        String type,
        Long chatId,
        Long messageId,
        String clientMessageId,
        String status,
        String timestamp,
        String text,
        String mediaUrl,
        String mediaType,
        Long mediaSizeBytes) {
}
