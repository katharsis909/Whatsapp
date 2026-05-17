const CHAT_PAGE_SIZE = 12;
const MESSAGE_PAGE_SIZE = 20;

const statusEl = document.getElementById("status");
const userIdInputEl = document.getElementById("user-id-input");
const conversationListEl = document.getElementById("conversation-list");
const chatTitleEl = document.getElementById("chat-title");
const chatSubtitleEl = document.getElementById("chat-subtitle");
const messagesEl = document.getElementById("messages");
const chatPageLabelEl = document.getElementById("chat-page-label");
const messagePageLabelEl = document.getElementById("message-page-label");
const chatPrevButtonEl = document.getElementById("chat-prev");
const chatNextButtonEl = document.getElementById("chat-next");
const messagePrevButtonEl = document.getElementById("message-prev");
const messageNextButtonEl = document.getElementById("message-next");
const formEl = document.getElementById("chat-form");
const inputEl = document.getElementById("message-input");
const sendButtonEl = document.getElementById("send-button");
const groupFormEl = document.getElementById("group-form");
const groupUsersInputEl = document.getElementById("group-users-input");
const directFormEl = document.getElementById("direct-form");
const directUserInputEl = document.getElementById("direct-user-input");

let socket = null;
let clientMessageCounter = 1;
let chatPage = 0;
let messagePage = 0;
let selectedChat = null;
let chatsByPage = new Map();
let messagesByChat = new Map();

window.addEventListener("load", () => {
    if (!currentUserId()) {
        userIdInputEl.value = "1";
    }
    resetForUser();
});

userIdInputEl.addEventListener("change", resetForUser);
chatPrevButtonEl.addEventListener("click", () => setChatPage(chatPage - 1));
chatNextButtonEl.addEventListener("click", () => setChatPage(chatPage + 1));
messagePrevButtonEl.addEventListener("click", () => setMessagePage(messagePage - 1));
messageNextButtonEl.addEventListener("click", () => setMessagePage(messagePage + 1));

groupFormEl.addEventListener("submit", async (event) => {
    event.preventDefault();

    const participantUserIds = parseUserIds(groupUsersInputEl.value);
    if (participantUserIds.length === 0) {
        setStatus("Add at least two other user ids.", true);
        return;
    }

    try {
        await apiFetch("/api/feature-testing/chats/group", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({
                ownerUserId: Number(currentUserId()),
                participantUserIds
            })
        });
        groupUsersInputEl.value = "";
        chatsByPage.clear();
        await loadChatPage(0);
        await setChatPage(0);
        setStatus("Group created");
    } catch (error) {
        setStatus(error.message, true);
    }
});

directFormEl.addEventListener("submit", async (event) => {
    event.preventDefault();

    const secondUserId = directUserInputEl.value.trim();
    if (!secondUserId || secondUserId === currentUserId()) {
        setStatus("Enter another user id.", true);
        return;
    }

    try {
        const chat = await apiFetch(`/api/feature-testing/chats/direct?firstUserId=${encodeURIComponent(currentUserId())}&secondUserId=${encodeURIComponent(secondUserId)}`);
        directUserInputEl.value = "";
        chatsByPage.clear();
        await loadChatPage(0);
        await loadChatPage(1);
        const summary = findLoadedChat(chat.chatId);
        if (summary) {
            await selectChat(summary);
        }
        setStatus("Direct chat ready");
    } catch (error) {
        setStatus(error.message, true);
    }
});

formEl.addEventListener("submit", async (event) => {
    event.preventDefault();

    const text = inputEl.value.trim();
    if (!selectedChat || !text || !socket || socket.readyState !== WebSocket.OPEN) {
        setStatus("Select a chat, connect, then type a message.", true);
        return;
    }

    const userId = currentUserId();
    socket.send(JSON.stringify({
        type: "SEND_MESSAGE",
        chatId: selectedChat.chatId,
        text,
        clientMessageId: `${userId}-${Date.now()}-${clientMessageCounter++}`
    }));
    inputEl.value = "";
    inputEl.focus();
});

async function resetForUser() {
    if (!currentUserId()) {
        userIdInputEl.value = "1";
    }

    selectedChat = null;
    chatPage = 0;
    messagePage = 0;
    chatsByPage = new Map();
    messagesByChat = new Map();
    renderChatHeader();
    renderMessages();
    connectSocket();
    await loadChatPage(0);
    await loadChatPage(1);
    renderConversations();
}

function connectSocket() {
    const userId = currentUserId();
    if (!userId) {
        setStatus("Enter user id", true);
        sendButtonEl.disabled = true;
        return;
    }

    if (socket) {
        socket.close();
    }

    const socketProtocol = window.location.protocol === "https:" ? "wss" : "ws";
    socket = new WebSocket(`${socketProtocol}://${window.location.host}/ws/chat?userId=${encodeURIComponent(userId)}`);
    setStatus(`Connecting as ${userId}`);

    socket.addEventListener("open", () => {
        setStatus(`Connected as ${userId}`);
        sendButtonEl.disabled = selectedChat == null;
    });

    socket.addEventListener("message", (messageEvent) => {
        const payload = JSON.parse(messageEvent.data);
        if (payload.type === "NEW_MESSAGE" || payload.type === "DELIVERY") {
            applyLiveMessage(payload);
            return;
        }
        if (payload.type === "ERROR") {
            setStatus(payload.message || "Socket error", true);
        }
    });

    socket.addEventListener("close", () => {
        setStatus("Disconnected");
        sendButtonEl.disabled = true;
    });

    socket.addEventListener("error", () => {
        setStatus("Connection error", true);
        sendButtonEl.disabled = true;
    });
}

async function setChatPage(nextPage) {
    if (nextPage < 0) {
        return;
    }
    await loadChatPage(nextPage);
    if (!chatsByPage.has(nextPage)) {
        return;
    }
    chatPage = nextPage;
    renderConversations();
    loadChatPage(chatPage + 1);
    if (chatPage > 0) {
        loadChatPage(chatPage - 1);
    }
}

async function setMessagePage(nextPage) {
    if (!selectedChat || nextPage < 0) {
        return;
    }
    await loadMessagePage(selectedChat.chatId, nextPage);
    if (!messagesForSelectedChat().has(nextPage)) {
        return;
    }
    messagePage = nextPage;
    renderMessages();
    loadMessagePage(selectedChat.chatId, messagePage + 1);
    if (messagePage > 0) {
        loadMessagePage(selectedChat.chatId, messagePage - 1);
    }
}

async function loadChatPage(page) {
    if (page < 0 || chatsByPage.has(page)) {
        return;
    }

    try {
        const data = await apiFetch(`/api/feature-testing/chats?userId=${encodeURIComponent(currentUserId())}&page=${page}&size=${CHAT_PAGE_SIZE}`);
        chatsByPage.set(page, data);
        renderConversations();
    } catch (error) {
        setStatus(error.message, true);
    }
}

async function loadMessagePage(chatId, page) {
    if (page < 0) {
        return;
    }

    const pages = messagesByChat.get(chatId) || new Map();
    if (pages.has(page)) {
        return;
    }

    try {
        const data = await apiFetch(`/api/feature-testing/chats/${chatId}/messages?userId=${encodeURIComponent(currentUserId())}&page=${page}&size=${MESSAGE_PAGE_SIZE}`);
        pages.set(page, data);
        messagesByChat.set(chatId, pages);
        if (selectedChat && selectedChat.chatId === chatId) {
            renderMessages();
        }
    } catch (error) {
        setStatus(error.message, true);
    }
}

async function selectChat(chat) {
    selectedChat = chat;
    messagePage = 0;
    renderChatHeader();
    renderMessages();
    await loadMessagePage(chat.chatId, 0);
    await loadMessagePage(chat.chatId, 1);
    renderMessages();
    sendButtonEl.disabled = !socket || socket.readyState !== WebSocket.OPEN;
}

function applyLiveMessage(payload) {
    const chatId = payload.chatId;
    const message = {
        messageId: payload.messageId,
        chatId,
        senderId: payload.senderId || Number(currentUserId()),
        text: payload.text,
        clientMessageId: payload.clientMessageId,
        mediaUrl: payload.mediaUrl,
        mediaType: payload.mediaType,
        mediaSizeBytes: payload.mediaSizeBytes,
        timestamp: payload.timestamp || new Date().toISOString()
    };

    const pages = messagesByChat.get(chatId) || new Map();
    const firstPage = pages.get(0);
    if (firstPage) {
        const alreadyExists = firstPage.items.some((item) => item.messageId === message.messageId);
        if (!alreadyExists) {
            firstPage.items = [...firstPage.items, message].slice(-MESSAGE_PAGE_SIZE);
            pages.set(0, firstPage);
            messagesByChat.set(chatId, pages);
        }
    }

    if (selectedChat && selectedChat.chatId === chatId) {
        renderMessages();
        messagesEl.scrollTop = messagesEl.scrollHeight;
    }

    chatsByPage.clear();
    loadChatPage(0);
    loadChatPage(1);
}

function renderConversations() {
    const pageData = chatsByPage.get(chatPage);
    chatPageLabelEl.textContent = `Page ${chatPage + 1}`;
    chatPrevButtonEl.disabled = chatPage === 0;
    chatNextButtonEl.disabled = !pageData || !pageData.hasNext;
    conversationListEl.innerHTML = "";

    if (!pageData || pageData.items.length === 0) {
        conversationListEl.innerHTML = `<div class="empty">No chats yet. Send a direct message or create a group.</div>`;
        return;
    }

    for (const chat of pageData.items) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = `conversation${selectedChat && selectedChat.chatId === chat.chatId ? " active" : ""}`;
        button.addEventListener("click", () => selectChat(chat));

        const title = document.createElement("div");
        title.className = "title";
        title.textContent = chat.title || `Chat ${chat.chatId}`;

        const badge = document.createElement("span");
        badge.className = "badge";
        badge.textContent = chat.type;

        const top = document.createElement("div");
        top.className = "row";
        top.append(title, badge);

        const preview = document.createElement("div");
        preview.className = "preview";
        preview.textContent = formatPreview(chat);

        button.append(top, preview);
        conversationListEl.append(button);
    }
}

function renderChatHeader() {
    if (!selectedChat) {
        chatTitleEl.textContent = "Select a chat";
        chatSubtitleEl.textContent = "User id defaults to 1";
        sendButtonEl.disabled = true;
        return;
    }

    chatTitleEl.textContent = selectedChat.title || `Chat ${selectedChat.chatId}`;
    chatSubtitleEl.textContent = `Chat ${selectedChat.chatId} with ${selectedChat.participantUserIds.join(", ")}`;
}

function renderMessages() {
    messagePageLabelEl.textContent = `Messages page ${messagePage + 1}`;
    messagePrevButtonEl.disabled = !selectedChat || messagePage === 0;
    const pageData = selectedChat ? messagesForSelectedChat().get(messagePage) : null;
    messageNextButtonEl.disabled = !pageData || !pageData.hasNext;

    if (!selectedChat) {
        messagesEl.innerHTML = `<div class="empty">Choose a person or group to load its first message page.</div>`;
        return;
    }

    if (!pageData) {
        messagesEl.innerHTML = `<div class="empty">Loading messages...</div>`;
        return;
    }

    if (pageData.items.length === 0) {
        messagesEl.innerHTML = `<div class="empty">No messages in this chat yet.</div>`;
        return;
    }

    messagesEl.innerHTML = "";
    for (const message of pageData.items) {
        const item = document.createElement("div");
        item.className = `message${String(message.senderId) === currentUserId() ? " mine" : ""}`;

        const meta = document.createElement("span");
        meta.className = "meta";
        meta.textContent = `User ${message.senderId} | ${formatTime(message.timestamp)}`;

        const text = document.createElement("div");
        text.textContent = message.text || "";

        item.append(meta, text);
        if (message.mediaUrl) {
            const media = document.createElement("div");
            media.className = "media";
            media.textContent = `${message.mediaType || "media"}: ${message.mediaUrl}`;
            item.append(media);
        }
        messagesEl.append(item);
    }
}

function messagesForSelectedChat() {
    if (!selectedChat) {
        return new Map();
    }
    return messagesByChat.get(selectedChat.chatId) || new Map();
}

function findLoadedChat(chatId) {
    for (const pageData of chatsByPage.values()) {
        const match = pageData.items.find((chat) => chat.chatId === chatId);
        if (match) {
            return match;
        }
    }
    return null;
}

function formatPreview(chat) {
    const time = formatTime(chat.lastTimestamp);
    const text = chat.lastText || "No messages yet";
    if (!chat.lastSenderId) {
        return `${text} | ${time}`;
    }
    return `User ${chat.lastSenderId}: ${text} | ${time}`;
}

function formatTime(timestamp) {
    if (!timestamp) {
        return "";
    }
    return new Date(timestamp).toLocaleString([], {
        month: "short",
        day: "numeric",
        hour: "2-digit",
        minute: "2-digit"
    });
}

function parseUserIds(value) {
    return value
        .split(",")
        .map((part) => Number(part.trim()))
        .filter((userId) => Number.isInteger(userId) && userId > 0 && String(userId) !== currentUserId());
}

async function apiFetch(url, options) {
    const response = await fetch(url, options);
    if (!response.ok) {
        const text = await response.text();
        throw new Error(text || `Request failed: ${response.status}`);
    }
    return response.json();
}

function currentUserId() {
    return userIdInputEl.value.trim();
}

function setStatus(message, isError = false) {
    statusEl.textContent = message;
    statusEl.classList.toggle("error", isError);
}
