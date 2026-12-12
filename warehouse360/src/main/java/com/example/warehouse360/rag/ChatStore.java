package com.example.warehouse360.rag;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.DeserializationFeature;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Service
class ChatStore {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();
    private static final int HISTORY_LIMIT = 16;
    private final ChatConversations conversations;
    private final ChatMessages messages;
    private final ToolRegistry tools;
    private final SavedReportFilters savedFilters;

    ChatStore(ChatConversations conversations, ChatMessages messages, ToolRegistry tools, SavedReportFilters savedFilters) {
        this.conversations = conversations;
        this.messages = messages;
        this.tools = tools;
        this.savedFilters = savedFilters;
    }

    @Transactional(readOnly = true)
    List<Summary> list(String owner) {
        return conversations.findByOwnerOrderByUpdatedDescIdDesc(owner).stream().map(ChatStore::summary).toList();
    }

    @Transactional
    View create(String owner) { return view(conversations.save(new ChatConversation(owner))); }

    @Transactional(readOnly = true)
    View open(Long id, String owner) { return view(owned(id, owner)); }

    @Transactional
    Summary rename(Long id, String owner, String title) {
        var chat = lock(id, owner);
        chat.title = title;
        return summary(chat);
    }

    @Transactional
    void delete(Long id, String owner) {
        var chat = lock(id, owner);
        messages.deleteByConversationId(id);
        messages.flush();
        conversations.delete(chat);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Context context(Long id, String owner, String question) {
        long revision = conversations.findRevision(id, owner).orElseThrow(ChatStore::missing);
        var recent = messages.recentHistory(id, PageRequest.of(0, HISTORY_LIMIT));
        var turns = new ArrayList<WarehouseAgent.Turn>();
        for (int i = recent.size() - 1; i >= 0; i--) {
            var message = recent.get(i);
            if (turns.isEmpty() && message.getRole().equals("model")) continue;
            turns.add(new WarehouseAgent.Turn(message.getRole(), message.getBody()));
        }
        turns.add(new WarehouseAgent.Turn("user", question));
        var latest = messages.latestReports(id, PageRequest.of(0, 1)).stream()
                .map(ChatStore::snapshots).flatMap(List::stream).reduce((left, right) -> right).orElse(null);
        return new Context(revision, turns, latest);
    }

    @Transactional
    View append(Long id, String owner, long revision, String question, WarehouseAgent.Reply reply) {
        var chat = lock(id, owner);
        if (chat.revision != revision) {
            throw new StaleConversation();
        }
        if (revision == 0 && chat.title.equals("New Chat")) {
            chat.title = question.codePoints().limit(80)
                    .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
        }
        messages.save(new ChatMessage(chat, "user", question, "[]"));
        chat.clearConfirmation();
        String answer = reply.text();
        if (reply.proposal() != null) {
            chat.confirmationToken = UUID.randomUUID().toString();
            chat.confirmationExpiry = Instant.now().plus(Duration.ofMinutes(5));
            chat.proposalJson = JSON.writeValueAsString(reply.proposal());
            answer += "\n" + actionName(reply.proposal()) + ": " + reply.proposal().details();
        }
        addReply(chat, answer, reply.sources(), reply.reports());
        return view(chat);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    View confirm(Long id, String token, Authentication user) {
        var chat = lock(id, user.getName());
        if (!token.equals(chat.confirmationToken) || !Instant.now().isBefore(chat.confirmationExpiry)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This confirmation has expired or already been used.");
        }
        var proposal = proposal(chat);
        Object result;
        try {
            result = tools.execute(proposal, user);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ex.getMessage());
        }
        chat.clearConfirmation();
        messages.save(new ChatMessage(chat, "user", "Confirmed " + actionName(proposal) + ".", "[]"));
        addReply(chat, "Confirmed and completed. " + actionName(proposal) + ": " + proposal.details()
                + operationResult(result), List.of(), List.of());
        return view(chat);
    }

    @Transactional
    View cancel(Long id, String token, Authentication user) {
        var chat = lock(id, user.getName());
        if (!token.equals(chat.confirmationToken)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This action is no longer pending.");
        }
        var action = actionName(proposal(chat));
        chat.clearConfirmation();
        messages.save(new ChatMessage(chat, "user", "Canceled " + action + ".", "[]"));
        addReply(chat, "Action canceled. Inventory was unchanged.", List.of(), List.of());
        return view(chat);
    }

    @Transactional(readOnly = true)
    ReportSnapshot report(Long id, Long messageId, UUID reportId, Authentication user) {
        requireReportAccess(user);
        owned(id, user.getName());
        return messages.reportPayload(id, messageId).stream().map(ChatStore::snapshots).flatMap(List::stream)
                .filter(report -> report.id().equals(reportId)).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report not found."));
    }

    @Transactional
    SavedFilter saveFilter(Long id, Long messageId, UUID reportId, String name, Authentication user) {
        var snapshot = report(id, messageId, reportId, user);
        return savedSummary(savedFilters.save(new SavedReportFilter(user.getName(), name,
                JSON.writeValueAsString(snapshot.query()))));
    }

    @Transactional(readOnly = true)
    List<SavedFilter> filters(Authentication user) {
        requireReportAccess(user);
        return savedFilters.findByOwnerOrderByIdDesc(user.getName()).stream().map(ChatStore::savedSummary).toList();
    }

    @Transactional(readOnly = true)
    ReportQuery savedQuery(Long filterId, Authentication user) {
        requireReportAccess(user);
        return JSON.readValue(ownedFilter(filterId, user.getName()).queryJson, ReportQuery.class);
    }

    @Transactional
    void removeFilter(Long filterId, Authentication user) {
        requireReportAccess(user);
        savedFilters.delete(ownedFilter(filterId, user.getName()));
    }

    @Transactional
    View addReport(Long id, String owner, ReportSnapshot report) {
        var chat = lock(id, owner);
        chat.clearConfirmation();
        messages.save(new ChatMessage(chat, "user", "Rerun saved report: " + report.title(), "[]"));
        addReply(chat, "New report generated from current warehouse data.", List.of(), List.of(report));
        return view(chat);
    }

    @Transactional(readOnly = true)
    void checkOwner(Long id, String owner) { owned(id, owner); }

    private SavedReportFilter ownedFilter(Long id, String owner) {
        return savedFilters.findByIdAndOwner(id, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved filter not found."));
    }

    private static SavedFilter savedSummary(SavedReportFilter item) { return new SavedFilter(item.id, item.name); }

    private static void requireReportAccess(Authentication user) {
        if (!WarehouseTools.permitted(user, false)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Report access denied.");
        }
    }

    private static String operationResult(Object result) {
        if (result instanceof com.example.warehouse360.dto.StockTransferResponseDTO transfer) {
            return "\nTransfer " + transfer.getTransferCode() + " (ID " + transfer.getId() + ") is " + transfer.getStatus() + ".";
        }
        if (result instanceof com.example.warehouse360.dto.InventoryResponseDTO row) {
            return "\nInventory #" + row.getId() + ": " + row.getQuantity() + " on hand, "
                    + row.getAvailableQuantity() + " available, reorder level " + row.getReorderLevel() + ".";
        }
        return "";
    }

    private void addReply(ChatConversation chat, String text, List<DocumentAssistant.Source> sources, List<ReportSnapshot> reports) {
        var message = new ChatMessage(chat, "model", text, JSON.writeValueAsString(sources));
        if (!reports.isEmpty()) message.reportsJson = JSON.writeValueAsString(reports);
        messages.save(message);
        chat.updated = Instant.now();
        chat.revision++;
    }

    private ChatConversation owned(Long id, String owner) {
        return conversations.findByIdAndOwner(id, owner).orElseThrow(ChatStore::missing);
    }

    private ChatConversation lock(Long id, String owner) {
        return conversations.lockOwned(id, owner).orElseThrow(ChatStore::missing);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found.");
    }

    private static Summary summary(ChatConversation chat) { return new Summary(chat.id, chat.title, chat.updated); }

    private View view(ChatConversation chat) {
        var history = messages.findByConversationIdOrderByIdAsc(chat.id).stream()
                .map(message -> new Message(message.id, message.role, message.body, message.createdAt,
                        List.of(JSON.readValue(message.sourcesJson, DocumentAssistant.Source[].class)),
                        snapshots(message.reportsJson).stream().map(ReportSnapshot::preview).toList())).toList();
        Pending pending = null;
        if (chat.confirmationToken != null && Instant.now().isBefore(chat.confirmationExpiry)) {
            var proposal = proposal(chat);
            pending = new Pending(chat.confirmationToken, chat.confirmationExpiry, actionName(proposal), proposal.details());
        }
        return new View(summary(chat), history, pending);
    }

    private static ToolRegistry.Proposal proposal(ChatConversation chat) {
        return JSON.readValue(chat.proposalJson, ToolRegistry.Proposal.class);
    }

    private static String actionName(ToolRegistry.Proposal proposal) { return proposal.tool().replace('_', ' '); }

    private static List<ReportSnapshot> snapshots(String json) {
        return json == null ? List.of() : List.of(JSON.readValue(json, ReportSnapshot[].class));
    }

    record Summary(Long id, String title, Instant updatedAt) {}
    record Message(Long id, String role, String text, Instant createdAt, List<DocumentAssistant.Source> sources,
                   List<ReportSnapshot.Preview> reports) {}
    record View(Summary conversation, List<Message> messages, Pending pending) {}
    record Pending(String token, Instant expiresAt, String action, String details) {}
    record Context(long revision, List<WarehouseAgent.Turn> turns, ReportSnapshot latestReport) {}
    record SavedFilter(Long id, String name) {}

    static final class StaleConversation extends ResponseStatusException {
        StaleConversation() {
            super(HttpStatus.CONFLICT, "Another message was saved while this reply was being prepared. Send your message again.");
        }
    }
}
