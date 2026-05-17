package com.example.Whatsapp.feature_testing.websocket;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<MessageEntity, Long> {

    interface MessageProjection {
        Long getMessageId();

        Long getChatId();

        Long getSenderId();

        String getText();

        String getClientMessageId();

        String getMediaUrl();

        String getMediaType();

        Long getMediaSizeBytes();

        OffsetDateTime getTimestamp();
    }

    Optional<MessageEntity> findByClientMessageId(String clientMessageId);

    List<MessageEntity> findByChatIdOrderByIdDesc(Long chatId);

    @Query(value = """
            select m.id as messageId,
                   m.chat_id as chatId,
                   m.sender_id as senderId,
                   m.text as text,
                   m.client_message_id as clientMessageId,
                   m.media_url as mediaUrl,
                   m.media_type as mediaType,
                   m.media_size_bytes as mediaSizeBytes,
                   m.created_at as timestamp
            from message m
            where m.chat_id = :chatId
            order by m.created_at desc, m.id desc
            limit :limit offset :offset
            """, nativeQuery = true)
    List<MessageProjection> findMessagePageDescending(
            @Param("chatId") Long chatId,
            @Param("limit") int limit,
            @Param("offset") int offset);
}
