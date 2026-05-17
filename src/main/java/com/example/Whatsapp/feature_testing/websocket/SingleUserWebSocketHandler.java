package com.example.Whatsapp.feature_testing.websocket;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.annotation.PostConstruct;

import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class SingleUserWebSocketHandler extends TextWebSocketHandler {

    private static final int SHARDS = 10;

    @SuppressWarnings("unchecked")
    private final Map<Long, WebSocketSession>[] shards = new Map[SHARDS];
    private final ObjectMapper objectMapper;
    private final DirectChatService directChatService;
    private final MessageService messageService;

    public SingleUserWebSocketHandler(
            ObjectMapper objectMapper,
            DirectChatService directChatService,
            MessageService messageService) {
        this.objectMapper = objectMapper;
        this.directChatService = directChatService;
        this.messageService = messageService;
    }

    @PostConstruct
    void initShards() {
        for (int i = 0; i < SHARDS; i++) {
            shards[i] = new ConcurrentHashMap<>();
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Long userId = extractUserId(session);
        if (userId == null) {
            session.close(CloseStatus.BAD_DATA.withReason("Missing userId query parameter"));
            return;
        }

        shard(userId).put(userId, session);
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(
                java.util.Map.of(
                        "type", "SERVER_CONNECTED",
                        "userId", userId,
                        "timestamp", Instant.now().toString()))));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        Long fromUserId = extractUserId(session);
        if (fromUserId == null) {
            session.close(CloseStatus.BAD_DATA.withReason("Missing userId query parameter"));
            return;
        }

        FeatureTestingMessageRequest request = parseRequest(message.getPayload());
        if (request == null) {
            sendRaw(session, java.util.Map.of(
                    "type", "ERROR",
                    "message", "Body must be valid JSON.",
                    "timestamp", Instant.now().toString()));
            return;
        }

        MessagePersistenceResult persisted;
        try {
            persisted = messageService.saveAndPrepareDeliveries(fromUserId, request);
        } catch (IllegalArgumentException ex) {
            sendRaw(session, java.util.Map.of(
                    "type", "ERROR",
                    "message", ex.getMessage(),
                    "timestamp", Instant.now().toString()));
            return;
        }

        MessageEntity savedMessage = persisted.message();
        sendDeliveryEvent(session, savedMessage, DeliveryStatus.SENT);

        List<Long> participantUserIds = directChatService.getParticipantUserIds(savedMessage.getChat().getId());
        for (Long participantUserId : participantUserIds) {
            if (participantUserId.equals(fromUserId)) {
                continue;
            }

            WebSocketSession recipientSession = shard(participantUserId).get(participantUserId);
            if (recipientSession == null || !recipientSession.isOpen()) {
                removeSession(participantUserId);
                continue;
            }

            try {
                sendNewMessageEvent(recipientSession, savedMessage);
                messageService.markDelivered(savedMessage.getId(), participantUserId);
                sendDeliveryEvent(session, savedMessage, DeliveryStatus.DELIVERED);
            } catch (Exception ex) {
                removeSession(participantUserId);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = extractUserId(session);
        if (userId != null) {
            removeSession(userId);
        }
    }

    private FeatureTestingMessageRequest parseRequest(String payload) {
        try {
            return objectMapper.readValue(payload, FeatureTestingMessageRequest.class);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private void sendDeliveryEvent(WebSocketSession session, MessageEntity message, DeliveryStatus status) throws IOException {
        DeliveryEventResponse response = new DeliveryEventResponse(
                "DELIVERY",
                message.getChat().getId(),
                message.getId(),
                message.getClientMessageId(),
                status.name(),
                Instant.now().toString(),
                message.getText(),
                message.getMediaUrl(),
                message.getMediaType(),
                message.getMediaSizeBytes());
        sendRaw(session, response);
    }

    private void sendNewMessageEvent(WebSocketSession session, MessageEntity message) throws IOException {
        NewMessageEventResponse response = new NewMessageEventResponse(
                "NEW_MESSAGE",
                message.getChat().getId(),
                message.getId(),
                message.getSenderId(),
                message.getText(),
                message.getClientMessageId(),
                message.getMediaUrl(),
                message.getMediaType(),
                message.getMediaSizeBytes(),
                message.getCreatedAt().toString());
        sendRaw(session, response);
    }

    private void sendRaw(WebSocketSession session, Object payload) throws IOException {
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
    }

    private Long extractUserId(WebSocketSession session) {
        URI uri = session.getUri();
        if (uri == null) {
            return null;
        }

        MultiValueMap<String, String> queryParams = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        String rawUserId = queryParams.getFirst("userId");
        if (isBlank(rawUserId)) {
            return null;
        }

        try {
            return Long.parseLong(rawUserId);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Map<Long, WebSocketSession> shard(Long userId) {
        return shards[shardIndex(userId)];
    }

    private int shardIndex(Long userId) {
        return (int) Math.floorMod(userId, SHARDS);
    }

    private void removeSession(Long userId) {
        shard(userId).remove(userId);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
