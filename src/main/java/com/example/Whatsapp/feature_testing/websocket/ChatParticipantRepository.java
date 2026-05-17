package com.example.Whatsapp.feature_testing.websocket;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatParticipantRepository extends JpaRepository<ChatParticipant, Long> {

    List<ChatParticipant> findByChatId(Long chatId);

    List<ChatParticipant> findByChatIdIn(Collection<Long> chatIds);

    Optional<ChatParticipant> findByChatIdAndUserId(Long chatId, Long userId);
}
