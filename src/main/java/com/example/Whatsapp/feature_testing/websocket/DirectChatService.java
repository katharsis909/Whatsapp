package com.example.Whatsapp.feature_testing.websocket;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DirectChatService {

    private final ChatRepository chatRepository;
    private final ChatParticipantRepository chatParticipantRepository;
    private final MessageRepository messageRepository;

    public DirectChatService(
            ChatRepository chatRepository,
            ChatParticipantRepository chatParticipantRepository,
            MessageRepository messageRepository) {
        this.chatRepository = chatRepository;
        this.chatParticipantRepository = chatParticipantRepository;
        this.messageRepository = messageRepository;
    }

    @Transactional
    public DirectChatResponse getOrCreateDirectChat(Long firstUserId, Long secondUserId) {
        validatePair(firstUserId, secondUserId);

        Chat existing = chatRepository.findExistingDirectChat(firstUserId, secondUserId).orElse(null);
        if (existing != null) {
            return new DirectChatResponse(existing.getId(), false);
        }

        Chat chat = new Chat();
        chat.setType(ChatType.DIRECT);
        chat.setCreatedAt(Instant.now());
        Chat savedChat = chatRepository.save(chat);

        createParticipant(savedChat, firstUserId);
        createParticipant(savedChat, secondUserId);

        return new DirectChatResponse(savedChat.getId(), true);
    }

    @Transactional
    public DirectChatResponse createGroupChat(CreateGroupChatRequest request) {
        if (request == null || request.ownerUserId() == null) {
            throw new IllegalArgumentException("ownerUserId is required.");
        }

        List<Long> participantUserIds = normalizeGroupParticipants(request.ownerUserId(), request.participantUserIds());
        if (participantUserIds.size() < 3) {
            throw new IllegalArgumentException("Group chat requires at least three participants.");
        }

        Chat chat = new Chat();
        chat.setType(ChatType.GROUP);
        chat.setCreatedAt(Instant.now());
        Chat savedChat = chatRepository.save(chat);

        for (Long participantUserId : participantUserIds) {
            createParticipant(savedChat, participantUserId);
        }

        return new DirectChatResponse(savedChat.getId(), true);
    }

    @Transactional(readOnly = true)
    public PageResponse<ChatSummaryResponse> getChatsForUser(Long userId, int page, int size) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required.");
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        List<ChatRepository.ChatSummaryProjection> rows = chatRepository.findChatSummaries(
                userId,
                safeSize + 1,
                safePage * safeSize);
        boolean hasNext = rows.size() > safeSize;
        List<ChatRepository.ChatSummaryProjection> pageRows = rows.stream()
                .limit(safeSize)
                .toList();

        List<Long> chatIds = pageRows.stream()
                .map(ChatRepository.ChatSummaryProjection::getChatId)
                .toList();
        Map<Long, List<Long>> participantsByChatId = participantsByChatId(chatIds);

        List<ChatSummaryResponse> items = pageRows.stream()
                .map(row -> toSummaryResponse(row, userId, participantsByChatId.getOrDefault(row.getChatId(), List.of())))
                .toList();
        return new PageResponse<>(safePage, safeSize, hasNext, items);
    }

    @Transactional(readOnly = true)
    public List<Long> getParticipantUserIds(Long chatId) {
        return chatParticipantRepository.findByChatId(chatId).stream()
                .map(ChatParticipant::getUserId)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageResponse> getMessagesForChat(Long chatId, Long userId, int page, int size) {
        if (chatId == null || userId == null) {
            throw new IllegalArgumentException("chatId and userId are required.");
        }
        verifyUserInChat(chatId, userId);

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        List<MessageRepository.MessageProjection> rows = messageRepository.findMessagePageDescending(
                chatId,
                safeSize + 1,
                safePage * safeSize);
        boolean hasNext = rows.size() > safeSize;

        List<MessageResponse> items = rows.stream()
                .limit(safeSize)
                .sorted(Comparator.comparing(MessageRepository.MessageProjection::getTimestamp)
                        .thenComparing(MessageRepository.MessageProjection::getMessageId))
                .map(row -> new MessageResponse(
                        row.getMessageId(),
                        row.getChatId(),
                        row.getSenderId(),
                        row.getText(),
                        row.getClientMessageId(),
                        row.getMediaUrl(),
                        row.getMediaType(),
                        row.getMediaSizeBytes(),
                        row.getTimestamp().toString()))
                .toList();
        return new PageResponse<>(safePage, safeSize, hasNext, items);
    }

    @Transactional(readOnly = true)
    public void verifyUserInChat(Long chatId, Long userId) {
        chatParticipantRepository.findByChatIdAndUserId(chatId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Sender is not a participant of chat " + chatId + "."));
    }

    @Transactional(readOnly = true)
    public Chat requireChat(Long chatId) {
        return chatRepository.findById(chatId)
                .orElseThrow(() -> new IllegalArgumentException("Chat " + chatId + " does not exist."));
    }

    private void createParticipant(Chat chat, Long userId) {
        ChatParticipant participant = new ChatParticipant();
        participant.setChat(chat);
        participant.setUserId(userId);
        chatParticipantRepository.save(participant);
    }

    private void validatePair(Long firstUserId, Long secondUserId) {
        if (firstUserId == null || secondUserId == null) {
            throw new IllegalArgumentException("Both participant ids are required.");
        }
        if (firstUserId.equals(secondUserId)) {
            throw new IllegalArgumentException("Direct chat requires two different users.");
        }
    }

    private List<Long> normalizeGroupParticipants(Long ownerUserId, List<Long> requestedParticipantUserIds) {
        LinkedHashMap<Long, Long> participantUserIds = new LinkedHashMap<>();
        participantUserIds.put(ownerUserId, ownerUserId);

        if (requestedParticipantUserIds != null) {
            requestedParticipantUserIds.stream()
                    .filter(Objects::nonNull)
                    .forEach(userId -> participantUserIds.put(userId, userId));
        }

        return new ArrayList<>(participantUserIds.values());
    }

    private Map<Long, List<Long>> participantsByChatId(List<Long> chatIds) {
        if (chatIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, List<Long>> participants = new LinkedHashMap<>();
        for (ChatParticipant participant : chatParticipantRepository.findByChatIdIn(chatIds)) {
            participants.computeIfAbsent(participant.getChat().getId(), ignored -> new ArrayList<>())
                    .add(participant.getUserId());
        }

        participants.values().forEach(userIds -> userIds.sort(Long::compareTo));
        return participants;
    }

    private ChatSummaryResponse toSummaryResponse(
            ChatRepository.ChatSummaryProjection row,
            Long currentUserId,
            List<Long> participantUserIds) {
        Long directUserId = null;
        if (ChatType.DIRECT.name().equals(row.getChatType())) {
            directUserId = participantUserIds.stream()
                    .filter(userId -> !userId.equals(currentUserId))
                    .findFirst()
                    .orElse(null);
        }

        String title = ChatType.GROUP.name().equals(row.getChatType())
                ? "Group " + row.getChatId()
                : "User " + directUserId;

        return new ChatSummaryResponse(
                row.getChatId(),
                row.getChatType(),
                participantUserIds,
                directUserId,
                title,
                row.getLastMessageId(),
                row.getLastSenderId(),
                row.getLastText(),
                row.getLastTimestamp() == null ? null : row.getLastTimestamp().toString());
    }
}
