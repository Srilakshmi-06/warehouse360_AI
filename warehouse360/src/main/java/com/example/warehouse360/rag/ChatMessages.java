package com.example.warehouse360.rag;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

interface ChatMessages extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByConversationIdOrderByIdAsc(Long id);
    @Query("""
            select message.role as role, message.body as body
            from ChatMessage message
            where message.conversation.id = :id
            order by message.id desc
            """)
    List<HistoryEntry> recentHistory(@Param("id") Long id, Pageable limit);
    void deleteByConversationId(Long id);

    interface HistoryEntry {
        String getRole();
        String getBody();
    }
}
