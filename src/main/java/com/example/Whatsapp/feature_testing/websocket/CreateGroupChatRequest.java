package com.example.Whatsapp.feature_testing.websocket;

import java.util.List;

public record CreateGroupChatRequest(
        Long ownerUserId,
        List<Long> participantUserIds) {
}
