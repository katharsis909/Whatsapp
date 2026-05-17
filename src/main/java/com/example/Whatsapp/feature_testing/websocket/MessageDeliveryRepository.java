package com.example.Whatsapp.feature_testing.websocket;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageDeliveryRepository extends JpaRepository<MessageDelivery, Long> {

    Optional<MessageDelivery> findByMessageIdAndUserId(Long messageId, Long userId);
}
