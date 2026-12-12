package com.example.warehouse360.rag;

import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WarehouseAgentTest {
    private static final JsonMapper JSON = JsonMapper.shared();
    private final GeminiClient gemini = mock(GeminiClient.class);
    private final WarehouseTools warehouse = mock(WarehouseTools.class);
    private final DocumentAssistant documents = mock(DocumentAssistant.class);
    private final ReportService reports = mock(ReportService.class);
    private final ToolRegistry tools = new ToolRegistry(warehouse, documents,
            Validation.buildDefaultValidatorFactory().getValidator(), reports);
    private final WarehouseAgent agent = new WarehouseAgent(gemini, tools);
    private final UsernamePasswordAuthenticationToken staff = user("staff@example.com", "ROLE_STAFF");

    @TempDir Path emptyDirectory;

    @BeforeEach
    void configure() { when(gemini.configured()).thenReturn(true); }

    @Test
    void checksCurrentStockForBothTurnsAndClarifiesInNewChat() {
        when(warehouse.stock(new ToolArguments.Stock(7L, 1L))).thenReturn(Map.of("availableQuantity", 19));
        when(warehouse.stock(new ToolArguments.Stock(7L, 2L))).thenReturn(Map.of("availableQuantity", 4));

        when(gemini.generate(anyString(), anyList(), anyList())).thenReturn(
                call("check_stock", "{\"productId\":7,\"warehouseId\":1}"), answer("Chennai has 19 Dell laptops."));
        var first = agent.answer(List.of(turn("user", "How many Dell laptops are available in Chennai?")), staff);
        assertEquals("Chennai has 19 Dell laptops.", first.text());

        when(gemini.generate(anyString(), anyList(), anyList())).thenAnswer(request -> {
            List<?> contents = request.getArgument(1);
            var body = JSON.valueToTree(contents);
            assertEquals("How many Dell laptops are available in Chennai?", body.path(0).path("parts").path(0).path("text").asText());
            assertEquals(first.text(), body.path(1).path("parts").path(0).path("text").asText());
            assertEquals("What about Coimbatore?", body.path(2).path("parts").path(0).path("text").asText());
            if (contents.size() == 3) return call("check_stock", "{\"productId\":7,\"warehouseId\":2}");
            assertEquals("signature", body.path(3).path("parts").path(0).path("thoughtSignature").asText());
            assertEquals(4, body.path(4).path("parts").path(0).path("functionResponse")
                    .path("response").path("result").path("availableQuantity").asInt());
            return answer("Coimbatore has 4 Dell laptops.");
        });
        assertEquals("Coimbatore has 4 Dell laptops.", agent.answer(List.of(
                turn("user", "How many Dell laptops are available in Chennai?"), turn("model", first.text()),
                turn("user", "What about Coimbatore?")), staff).text());

        doAnswer(request -> {
            List<?> history = request.getArgument(1);
            assertEquals(1, history.size());
            return answer("Which product do you mean?");
        }).when(gemini).generate(anyString(), anyList(), anyList());
        assertEquals("Which product do you mean?",
                agent.answer(List.of(turn("user", "What about Coimbatore?")), staff).text());
        verify(warehouse).stock(new ToolArguments.Stock(7L, 1L));
        verify(warehouse).stock(new ToolArguments.Stock(7L, 2L));
    }

    @Test
    void documentOnlyAndHybridAnswersUseRetrievedCitations() {
        var source = new DocumentAssistant.Source("warehouse-sop.pdf", 2);
        when(documents.search("replenishment procedure")).thenReturn(
                List.of(new DocumentAssistant.Chunk(source, "Review the reorder alert and request a transfer.")));
        when(warehouse.lowStock(new ToolArguments.OptionalWarehouse(1L))).thenReturn(
                Map.of("items", List.of(Map.of("productName", "Dell laptop"))));
        var search = call("search_documents", "{\"query\":\"replenishment procedure\"}");
        when(gemini.generate(anyString(), anyList(), anyList())).thenReturn(search,
                answer("Review the reorder alert and request a transfer [S1]."),
                call("find_low_stock", "{\"warehouseId\":1}"), search,
                answer("Dell laptops are low. Review the reorder alert [warehouse-sop.pdf, p. 2]."));
        assertEquals(List.of(source), agent.answer(List.of(turn("user", "How do I replenish stock?")), staff).sources());
        var hybrid = agent.answer(List.of(turn("user", "Which products are low in Chennai and what is the replenishment procedure?")), staff);
        assertEquals(List.of(source), hybrid.sources());
        assertTrue(hybrid.text().contains("[warehouse-sop.pdf, p. 2]"));
        verify(warehouse).lowStock(new ToolArguments.OptionalWarehouse(1L));
        verify(documents, times(2)).search("replenishment procedure");
    }

    @Test
    void invalidArgumentsAndStaffApprovalFailBeforeServiceExecution() {
        for (String args : List.of("{\"inventoryId\":1,\"quantity\":0}",
                "{\"inventoryId\":1,\"quantity\":1.5}", "{\"inventoryId\":1,\"quantity\":\"2\"}",
                "{\"inventoryId\":1,\"quantity\":2,\"extra\":true}", "{\"quantity\":2}")) {
            assertThrows(IllegalArgumentException.class, () -> tools.invoke("stock_out", JSON.readTree(args), staff));
        }
        var approval = JSON.readTree("{\"transferId\":9}");
        assertThrows(IllegalArgumentException.class, () -> tools.invoke("approve_transfer", approval, staff));
        assertThrows(IllegalArgumentException.class,
                () -> tools.execute(new ToolRegistry.Proposal("approve_transfer", approval, ""), staff));
        assertThrows(IllegalArgumentException.class, () -> tools.invoke("unknown_tool", approval, staff));
        assertTrue(tools.declarations(staff).stream().noneMatch(tool -> tool.get("name").equals("approve_transfer")));
        verifyNoInteractions(warehouse);
    }

    @Test
    void returnsDocumentErrorToGeminiAndPropagatesGeminiOutage() {
        var empty = new DocumentAssistant(gemini, emptyDirectory.toString());
        when(documents.search("procedure")).thenAnswer(request -> empty.search("procedure"));
        doAnswer(request -> {
            List<?> contents = request.getArgument(1);
            if (contents.size() == 1) return call("search_documents", "{\"query\":\"procedure\"}");
            assertTrue(JSON.valueToTree(contents).path(2).path("parts").path(0).path("functionResponse")
                    .path("response").path("error").asText().contains("searchable PDF"));
            return answer("The warehouse documents are unavailable.");
        }).when(gemini).generate(anyString(), anyList(), anyList());
        var history = List.of(turn("user", "What is the procedure?"));
        assertTrue(agent.answer(history, staff).sources().isEmpty());
        doThrow(GeminiClient.unavailable()).when(gemini).generate(anyString(), anyList(), anyList());
        assertEquals(502, assertThrows(ResponseStatusException.class, () -> agent.answer(history, staff))
                .getStatusCode().value());
    }

    @Test
    void boundsToolCalls() {
        when(gemini.generate(anyString(), anyList(), anyList())).thenReturn(call("get_inventory_value", "{}"));
        when(warehouse.value(new ToolArguments.Empty())).thenReturn(Map.of("totalInventoryValue", 100));
        assertTrue(agent.answer(List.of(turn("user", "How much inventory value is there?")), staff)
                .text().contains("limit"));
        verify(warehouse, times(10)).value(new ToolArguments.Empty());
    }

    @Test
    void generatesFilteredSnapshotAndReusesItForDownload() {
        var query = new ReportQuery(ReportQuery.Kind.STOCK_BY_WAREHOUSE, List.of(1L, 2L), 7L,
                com.example.warehouse360.enums.ProductCategory.ELECTRONICS, null, null);
        var snapshot = new ReportSnapshot(java.util.UUID.randomUUID(), "Stock by warehouse", query,
                java.time.Instant.now(), "Chennai, Coimbatore | Electronics",
                List.of("Warehouse", "Available units", "On hand", "Reserved", "Incoming"),
                List.of(List.of("Chennai", 19, 20, 1, 0)), new ReportSnapshot.Chart("bar", 0, List.of(1), "units"), "");
        when(reports.generate(query)).thenReturn(snapshot);
        when(gemini.generate(anyString(), anyList(), anyList())).thenReturn(
                call("generate_report", "{\"kind\":\"STOCK_BY_WAREHOUSE\",\"warehouseIds\":[1,2],\"productId\":7,\"category\":\"ELECTRONICS\"}"),
                answer("The comparison report is ready."),
                call("reuse_latest_report", "{}"), answer("Download the same report below."));
        var report = agent.answer(List.of(turn("user", "Compare stocks for Electronics")), staff);
        assertEquals(List.of(snapshot), report.reports());
        var download = agent.answer(List.of(turn("user", "Download that as CSV")), staff, snapshot);
        assertEquals(List.of(snapshot), download.reports());
        verify(reports, times(1)).generate(query);
    }

    private static WarehouseAgent.Turn turn(String role, String text) { return new WarehouseAgent.Turn(role, text); }

    private static JsonNode call(String name, String args) {
        return JSON.valueToTree(Map.of("role", "model", "parts", List.of(Map.of("thoughtSignature", "signature",
                "functionCall", Map.of("name", name, "args", JSON.readTree(args))))));
    }

    private static JsonNode answer(String text) {
        return JSON.valueToTree(Map.of("role", "model", "parts", List.of(Map.of("text", text))));
    }

    static UsernamePasswordAuthenticationToken user(String email, String role) {
        return UsernamePasswordAuthenticationToken.authenticated(email, "", List.of(new SimpleGrantedAuthority(role)));
    }
}
