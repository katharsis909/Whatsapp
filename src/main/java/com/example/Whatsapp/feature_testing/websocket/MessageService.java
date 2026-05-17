package com.example.Whatsapp.feature_testing.websocket;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {

    private final DirectChatService directChatService;
    private final MessageRepository messageRepository;
    private final MessageDeliveryRepository messageDeliveryRepository;

    public MessageService(
            DirectChatService directChatService,
            MessageRepository messageRepository,
            MessageDeliveryRepository messageDeliveryRepository) {
        this.directChatService = directChatService;
        this.messageRepository = messageRepository;
        this.messageDeliveryRepository = messageDeliveryRepository;
    }

    @Transactional
    public MessagePersistenceResult saveAndPrepareDeliveries(Long senderId, FeatureTestingMessageRequest request) {
        validateRequest(senderId, request);

        if (!isBlank(request.clientMessageId())) {
            MessageEntity duplicate = messageRepository.findByClientMessageId(request.clientMessageId()).orElse(null);
            if (duplicate != null) {
                List<MessageDelivery> deliveries = new ArrayList<>();
                for (Long participantUserId : directChatService.getParticipantUserIds(duplicate.getChat().getId())) {
                    if (!participantUserId.equals(senderId)) {
                        messageDeliveryRepository.findByMessageIdAndUserId(duplicate.getId(), participantUserId)
                                .ifPresent(deliveries::add);
                    }
                }
                return new MessagePersistenceResult(duplicate, deliveries, true);
            }
        }

        Chat chat = directChatService.requireChat(request.chatId());
        directChatService.verifyUserInChat(chat.getId(), senderId);

        MessageEntity message = new MessageEntity();
        message.setChat(chat);
        message.setSenderId(senderId);
        message.setText(normalize(request.text()));
        message.setCreatedAt(Instant.now());
        message.setClientMessageId(normalize(request.clientMessageId()));
        message.setMediaUrl(normalize(request.mediaUrl()));
        message.setMediaType(normalize(request.mediaType()));
        message.setMediaSizeBytes(request.mediaSizeBytes());

        MessageEntity savedMessage;
        try {
            savedMessage = messageRepository.saveAndFlush(message);
        } catch (DataIntegrityViolationException ex) {
            if (!isBlank(request.clientMessageId())) {
                MessageEntity duplicate = messageRepository.findByClientMessageId(request.clientMessageId()).orElseThrow(() -> ex);
                List<MessageDelivery> deliveries = new ArrayList<>();
                for (Long participantUserId : directChatService.getParticipantUserIds(duplicate.getChat().getId())) {
                    if (!participantUserId.equals(senderId)) {
                        messageDeliveryRepository.findByMessageIdAndUserId(duplicate.getId(), participantUserId)
                                .ifPresent(deliveries::add);
                    }
                }
                return new MessagePersistenceResult(duplicate, deliveries, true);
            }
            throw ex;
        }

        List<MessageDelivery> deliveries = new ArrayList<>();
        for (Long participantUserId : directChatService.getParticipantUserIds(chat.getId())) {
            if (participantUserId.equals(senderId)) {
                continue;
            }

            MessageDelivery delivery = new MessageDelivery();
            delivery.setMessageId(savedMessage.getId());
            delivery.setUserId(participantUserId);
            delivery.setStatus(DeliveryStatus.SENT);
            delivery.setUpdatedAt(Instant.now());
            deliveries.add(messageDeliveryRepository.save(delivery));
        }

        return new MessagePersistenceResult(savedMessage, deliveries, false);
    }

    @Transactional
    public MessageDelivery markDelivered(Long messageId, Long userId) {
        MessageDelivery delivery = messageDeliveryRepository.findByMessageIdAndUserId(messageId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery row not found for message " + messageId + " and user " + userId + "."));
        delivery.setStatus(DeliveryStatus.DELIVERED);
        delivery.setUpdatedAt(Instant.now());
        return messageDeliveryRepository.save(delivery);
    }

    private void validateRequest(Long senderId, FeatureTestingMessageRequest request) {
        if (request == null || request.chatId() == null) {
            throw new IllegalArgumentException("Body must include chatId.");
        }
        if (isBlank(request.text()) && isBlank(request.mediaUrl())) {
            throw new IllegalArgumentException("Body must include text or media.");
        }
        if (!isBlank(request.mediaUrl()) && isBlank(request.mediaType())) {
            throw new IllegalArgumentException("mediaType is required when mediaUrl is present.");
        }
        directChatService.verifyUserInChat(request.chatId(), senderId);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String normalize(String value) {
        return isBlank(value) ? null : value.trim();
    }
}
