package com.example.Whatsapp.feature_testing.websocket;

import java.util.List;

public record ChatSummaryResponse(
        Long chatId,
        String type,
        List<Long> participantUserIds,
        Long directUserId,
        String title,
        Long lastMessageId,
        Long lastSenderId,
        String lastText,
        String lastTimestamp) {
}
