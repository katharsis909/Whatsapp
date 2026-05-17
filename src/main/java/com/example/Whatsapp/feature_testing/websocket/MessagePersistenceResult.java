package com.example.Whatsapp.feature_testing.websocket;

import java.util.List;

public record MessagePersistenceResult(
        MessageEntity message,
        List<MessageDelivery> deliveries,
        boolean duplicate) {
}
