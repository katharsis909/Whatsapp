package com.example.Whatsapp.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "messages")
public class Message {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(optional = false)
	private Chat chat;

	@ManyToOne(optional = false)
	private User sender;

	@Enumerated(EnumType.STRING)
	private MessageType type;

	@Column(length = 4000)
	private String text;

	private String mediaUrl;
	private String mediaMimeType;
	private Long mediaSizeBytes;

	private Instant createdAt = Instant.now();

	@Enumerated(EnumType.STRING)
	private Status status = Status.SENT;

	public enum Status {
		SENT, DELIVERED, READ
	}

	public enum MessageType {
		TEXT, IMAGE, VIDEO, AUDIO, FILE
	}

	public Long getId() {
		return id;
	}

	public Chat getChat() {
		return chat;
	}

	public void setChat(Chat chat) {
		this.chat = chat;
	}

	public User getSender() {
		return sender;
	}

	public void setSender(User sender) {
		this.sender = sender;
	}

	public MessageType getType() {
		return type;
	}

	public void setType(MessageType type) {
		this.type = type;
	}

	public String getText() {
		return text;
	}

	public void setText(String text) {
		this.text = text;
	}

	public String getMediaUrl() {
		return mediaUrl;
	}

	public void setMediaUrl(String mediaUrl) {
		this.mediaUrl = mediaUrl;
	}

	public String getMediaMimeType() {
		return mediaMimeType;
	}

	public void setMediaMimeType(String mediaMimeType) {
		this.mediaMimeType = mediaMimeType;
	}

	public Long getMediaSizeBytes() {
		return mediaSizeBytes;
	}

	public void setMediaSizeBytes(Long mediaSizeBytes) {
		this.mediaSizeBytes = mediaSizeBytes;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		this.status = status;
	}
}
