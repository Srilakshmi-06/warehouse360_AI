package com.example.warehouse360.rag;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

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

    @Query("select message.reportsJson from ChatMessage message where message.conversation.id = :id and message.reportsJson is not null order by message.id desc")
    List<String> latestReports(@Param("id") Long id, Pageable limit);

    @Query("select message.reportsJson from ChatMessage message where message.id = :messageId and message.conversation.id = :chatId")
    Optional<String> reportPayload(@Param("chatId") Long chatId, @Param("messageId") Long messageId);

    interface HistoryEntry {
        String getRole();
        String getBody();
    }
}
