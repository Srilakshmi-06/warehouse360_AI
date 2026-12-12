package com.example.warehouse360.rag;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "assistant_messages", indexes = @Index(columnList = "conversation_id,id"))
class ChatMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    ChatConversation conversation;
    @Column(nullable = false, length = 12)
    String role;
    @Lob @Column(nullable = false, length = 65_535)
    String body;
    @Lob @Column(nullable = false, length = 65_535)
    String sourcesJson;
    @Lob
    String reportsJson;
    @Column(nullable = false)
    Instant createdAt = Instant.now();

    protected ChatMessage() {}

    ChatMessage(ChatConversation conversation, String role, String body, String sourcesJson) {
        this.conversation = conversation;
        this.role = role;
        this.body = body;
        this.sourcesJson = sourcesJson;
    }
}
