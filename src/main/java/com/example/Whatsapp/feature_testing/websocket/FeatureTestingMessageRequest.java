package com.example.Whatsapp.feature_testing.websocket;

public record FeatureTestingMessageRequest(
        String type,
        Long chatId,
        String text,
        String clientMessageId,
        String mediaUrl,
        String mediaType,
        Long mediaSizeBytes) {
}
