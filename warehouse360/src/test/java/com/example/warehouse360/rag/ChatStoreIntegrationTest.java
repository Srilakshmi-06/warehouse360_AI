package com.example.warehouse360.rag;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.Filter;

import java.util.List;
import java.util.UUID;

import static com.example.warehouse360.rag.WarehouseAgentTest.user;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.show-sql=false")
class ChatStoreIntegrationTest {
    @Autowired ChatStore chats;
    @Autowired AssistantController controller;
    @MockitoBean WarehouseTools warehouse;
    @MockitoBean WarehouseAgent agent;
    @Autowired WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") Filter securityFilter;

    @Test
    void storesAndProtectsReportSnapshotsAndSavedFilters() {
        String owner = UUID.randomUUID() + "@example.com";
        var staff = user(owner, "ROLE_STAFF");
        var other = user(UUID.randomUUID() + "@example.com", "ROLE_ADMIN");
        long id = chats.create(owner).conversation().id();
        var query = new ReportQuery(ReportQuery.Kind.STOCK_BY_WAREHOUSE, List.of(2L), 7L, null, null, null);
        var snapshot = new ReportSnapshot(UUID.randomUUID(), "Stock by warehouse", query,
                java.time.Instant.now(), "Coimbatore", List.of("Warehouse", "Available units", "On hand", "Reserved", "Incoming"),
                List.of(List.of("Coimbatore", 4, 4, 0, 0)), new ReportSnapshot.Chart("bar", 0, List.of(1), "units"), "");
        try {
            var view = chats.append(id, owner, 0, "Compare stock", new WarehouseAgent.Reply("Report", List.of(), null, List.of(snapshot)));
            long messageId = view.messages().get(1).id();
            assertEquals(snapshot.id(), chats.open(id, owner).messages().get(1).reports().get(0).id());
            assertEquals(snapshot.csv(), controller.csv(id, messageId, snapshot.id(), staff).getBody());
            assertEquals(query, chats.context(id, owner, "Download that").latestReport().query());
            notFound(() -> chats.report(id, messageId, snapshot.id(), other));
            var filter = chats.saveFilter(id, messageId, snapshot.id(), "Coimbatore stock", staff);
            try {
                assertEquals(query, chats.savedQuery(filter.id(), staff));
                assertTrue(chats.filters(other).isEmpty());
                notFound(() -> chats.savedQuery(filter.id(), other));
            } finally {
                chats.removeFilter(filter.id(), staff);
            }
        } finally {
            chats.delete(id, owner);
        }
    }

    @Test
    void retriesAgainstNewHistoryWhenAnotherTurnWinsTheSave() {
        String owner = UUID.randomUUID() + "@example.com";
        var staff = user(owner, "ROLE_STAFF");
        long id = chats.create(owner).conversation().id();
        var concurrentReply = new WarehouseAgent.Reply("Earlier answer", List.of(), null);
        when(agent.answer(anyList(), eq(staff))).thenAnswer(call -> {
            chats.append(id, owner, 0, "Earlier question", concurrentReply);
            return new WarehouseAgent.Reply("Stale answer", List.of(), null);
        }).thenAnswer(call -> {
            List<WarehouseAgent.Turn> turns = call.getArgument(0);
            assertEquals(List.of("Earlier question", "Earlier answer", "Follow-up"),
                    turns.stream().map(WarehouseAgent.Turn::text).toList());
            return new WarehouseAgent.Reply("Fresh answer", List.of(), null);
        });
        try {
            var view = controller.send(id, new AssistantController.Question("Follow-up"), staff);
            assertEquals(List.of("Earlier question", "Earlier answer", "Follow-up", "Fresh answer"),
                    view.messages().stream().map(ChatStore.Message::text).toList());
        } finally {
            chats.delete(id, owner);
        }
    }

    @Test
    void staffCanCreateAChatWithCsrfAndOnlyTheOwnerCanOpenIt() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityFilter).build();
        String path = "/api/assistant/conversations";
        String owner = UUID.randomUUID() + "@example.com";
        var ownerSession = staffSession(owner);
        var otherSession = staffSession(UUID.randomUUID() + "@example.com");
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).session(ownerSession)).andExpect(status().isForbidden());
        String csrfBody = mvc.perform(get("/api/auth/csrf").session(ownerSession)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var csrf = JsonMapper.shared().readTree(csrfBody);
        String body = mvc.perform(post(path).session(ownerSession)
                        .header(csrf.path("headerName").asText(), csrf.path("token").asText()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = JsonMapper.shared().readTree(body).path("conversation").path("id").asLong();
        try {
            when(agent.answer(anyList(), any())).thenReturn(new WarehouseAgent.Reply("Reply", List.of(), null));
            for (int turn = 1; turn <= 3; turn++) {
                mvc.perform(post(path + "/" + id + "/messages").session(ownerSession)
                                .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                                .contentType("application/json").content("{\"question\":\"hello\"}"))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.messages.length()").value(turn * 2));
            }
            verify(agent, times(3)).answer(anyList(), any());
            mvc.perform(get(path + "/" + id).session(otherSession)).andExpect(status().isNotFound());
            mvc.perform(get(path + "/" + id).session(ownerSession)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.conversation.id").value(id))
                    .andExpect(jsonPath("$.messages").isArray());
        } finally {
            chats.delete(id, owner);
        }
    }

    private static MockHttpSession staffSession(String email) {
        var session = new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(user(email, "ROLE_STAFF")));
        return session;
    }

    @Test
    void reopensOrderedMessagesAndCitationsAndChecksOwnershipForEveryOperation() {
        String owner = UUID.randomUUID() + "@example.com";
        String other = UUID.randomUUID() + "@example.com";
        long id = chats.create(owner).conversation().id();
        try {
            String question = "How many Dell laptops are available in Chennai?";
            var source = new DocumentAssistant.Source("warehouse-sop.pdf", 3);
            var context = chats.context(id, owner, question);
            assertEquals(List.of(new WarehouseAgent.Turn("user", question)), context.turns());
            String answer = "Chennai has 19 Dell laptops. ".repeat(30);
            chats.append(id, owner, context.revision(), question,
                    new WarehouseAgent.Reply(answer, List.of(source), null));

            var opened = chats.open(id, owner);
            assertEquals(question, opened.conversation().title());
            assertEquals(List.of("user", "model"), opened.messages().stream().map(ChatStore.Message::role).toList());
            assertEquals(List.of(source), opened.messages().get(1).sources());
            assertEquals(answer, opened.messages().get(1).text());
            assertEquals(3, chats.context(id, owner, "What about Coimbatore?").turns().size());

            assertTrue(chats.list(other).isEmpty());
            notFound(() -> chats.open(id, other));
            notFound(() -> chats.rename(id, other, "Stolen"));
            notFound(() -> chats.delete(id, other));
            notFound(() -> chats.context(id, other, "Read their chat"));
            notFound(() -> chats.append(id, other, 1, "Write their chat", new WarehouseAgent.Reply("", List.of(), null)));
            notFound(() -> chats.confirm(id, UUID.randomUUID().toString(), user(other, "ROLE_ADMIN")));
            assertEquals("December inventory", chats.rename(id, owner, "December inventory").title());
        } finally {
            chats.delete(id, owner);
        }
        assertTrue(chats.list(owner).isEmpty());
    }

    @Test
    void storesExactPreviewAndConfirmsOnce() {
        String owner = UUID.randomUUID() + "@example.com";
        var staff = user(owner, "ROLE_STAFF");
        long id = chats.create(owner).conversation().id();
        long differentChat = chats.create(owner).conversation().id();
        try {
            var args = JsonMapper.shared().readTree("{\"inventoryId\":9,\"quantity\":2,\"remarks\":\"Delivery\"}");
            var proposal = new ToolRegistry.Proposal("stock_in", args, "2 Dell laptops at Chennai");
            var staged = chats.append(id, owner, 0, "Stock in 2 Dell laptops at Chennai",
                    new WarehouseAgent.Reply("Review this action.", List.of(), proposal));
            String token = staged.pending().token();
            assertEquals(token, chats.open(id, owner).pending().token());
            verifyNoInteractions(warehouse);
            assertEquals(409, assertThrows(ResponseStatusException.class, () -> chats.confirm(differentChat, token, staff))
                    .getStatusCode().value());
            assertNull(chats.confirm(id, token, staff).pending());
            assertEquals(409, assertThrows(ResponseStatusException.class, () -> chats.confirm(id, token, staff))
                    .getStatusCode().value());
            verify(warehouse, times(1)).stockIn(new ToolArguments.StockChange(9L, 2, "Delivery"));
        } finally {
            chats.delete(id, owner);
            chats.delete(differentChat, owner);
        }
    }

    private static void notFound(org.junit.jupiter.api.function.Executable operation) {
        assertEquals(404, assertThrows(ResponseStatusException.class, operation).getStatusCode().value());
    }
}
