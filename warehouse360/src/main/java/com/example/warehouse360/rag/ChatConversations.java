package com.example.warehouse360.rag;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

interface ChatConversations extends JpaRepository<ChatConversation, Long> {
    List<ChatConversation> findByOwnerOrderByUpdatedDescIdDesc(String owner);
    Optional<ChatConversation> findByIdAndOwner(Long id, String owner);

    @Query("select chat.revision from ChatConversation chat where chat.id = :id and chat.owner = :owner")
    Optional<Long> findRevision(@Param("id") Long id, @Param("owner") String owner);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select chat from ChatConversation chat where chat.id = :id and chat.owner = :owner")
    Optional<ChatConversation> lockOwned(@Param("id") Long id, @Param("owner") String owner);
}
