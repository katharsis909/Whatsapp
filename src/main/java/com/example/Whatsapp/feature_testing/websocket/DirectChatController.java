package com.example.Whatsapp.feature_testing.websocket;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feature-testing/chats")
public class DirectChatController {

    private final DirectChatService directChatService;

    public DirectChatController(DirectChatService directChatService) {
        this.directChatService = directChatService;
    }

    @GetMapping("/direct")
    public DirectChatResponse getOrCreateDirectChat(
            @RequestParam Long firstUserId,
            @RequestParam Long secondUserId) {
        return directChatService.getOrCreateDirectChat(firstUserId, secondUserId);
    }

    @PostMapping("/group")
    public DirectChatResponse createGroupChat(@RequestBody CreateGroupChatRequest request) {
        return directChatService.createGroupChat(request);
    }

    @GetMapping
    public PageResponse<ChatSummaryResponse> getChats(
            @RequestParam(defaultValue = "1") Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return directChatService.getChatsForUser(userId, page, size);
    }

    @GetMapping("/{chatId}/messages")
    public PageResponse<MessageResponse> getMessages(
            @PathVariable Long chatId,
            @RequestParam(defaultValue = "1") Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return directChatService.getMessagesForChat(chatId, userId, page, size);
    }
}
