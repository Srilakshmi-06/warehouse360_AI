package com.example.warehouse360.rag;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "assistant_conversations", indexes = @Index(columnList = "owner_email,updated_at"))
class ChatConversation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    @Column(name = "owner_email", nullable = false, length = 254)
    String owner;
    @Column(nullable = false, length = 160)
    String title = "New Chat";
    @Column(name = "updated_at", nullable = false)
    Instant updated = Instant.now();
    @Column(nullable = false)
    long revision;
    @Column(length = 36)
    String confirmationToken;
    Instant confirmationExpiry;
    @Lob
    String proposalJson;

    protected ChatConversation() {}

    ChatConversation(String owner) { this.owner = owner; }

    void clearConfirmation() {
        confirmationToken = null;
        confirmationExpiry = null;
        proposalJson = null;
    }
}
