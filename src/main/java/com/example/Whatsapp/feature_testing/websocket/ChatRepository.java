package com.example.Whatsapp.feature_testing.websocket;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRepository extends JpaRepository<Chat, Long> {

    interface ChatSummaryProjection {
        Long getChatId();

        String getChatType();

        Long getLastMessageId();

        Long getLastSenderId();

        String getLastText();

        OffsetDateTime getLastTimestamp();
    }

    @Query(value = """
            select c.*
            from chat c
            join chat_participant p1 on p1.chat_id = c.id and p1.user_id = :firstUserId
            join chat_participant p2 on p2.chat_id = c.id and p2.user_id = :secondUserId
            where c.type = 'DIRECT'
              and (
                  select count(*)
                  from chat_participant cp
                  where cp.chat_id = c.id
              ) = 2
            """, nativeQuery = true)
    Optional<Chat> findExistingDirectChat(
            @Param("firstUserId") Long firstUserId,
            @Param("secondUserId") Long secondUserId);

    @Query(value = """
            select c.id as chatId,
                   c.type as chatType,
                   lm.id as lastMessageId,
                   lm.sender_id as lastSenderId,
                   lm.text as lastText,
                   coalesce(lm.created_at, c.created_at) as lastTimestamp
            from chat c
            join chat_participant me on me.chat_id = c.id and me.user_id = :userId
            left join message lm on lm.id = (
                select m2.id
                from message m2
                where m2.chat_id = c.id
                order by m2.created_at desc, m2.id desc
                limit 1
            )
            order by coalesce(lm.created_at, c.created_at) desc, c.id desc
            limit :limit offset :offset
            """, nativeQuery = true)
    List<ChatSummaryProjection> findChatSummaries(
            @Param("userId") Long userId,
            @Param("limit") int limit,
            @Param("offset") int offset);
}
