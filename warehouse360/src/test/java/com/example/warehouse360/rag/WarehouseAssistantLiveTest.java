package com.example.warehouse360.rag;

import com.example.warehouse360.service.ProductService;
import com.example.warehouse360.service.WarehouseService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.Locale;
import java.util.UUID;

import static com.example.warehouse360.rag.WarehouseAgentTest.user;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.jpa.show-sql=false")
@EnabledIfEnvironmentVariable(named = "WAREHOUSE360_RUN_LIVE_TEST", matches = "true")
class WarehouseAssistantLiveTest {
    @Autowired AssistantController controller;
    @Autowired ProductService products;
    @Autowired WarehouseService warehouses;
    @MockitoSpyBean WarehouseTools tools;

    @Test
    void followsUpWithLiveStockAndClarifiesInANewChat() {
        var dell = products.getAllProducts().stream().filter(product ->
                contains(product.getName(), "dell") && contains(product.getName(), "laptop")).findFirst()
                .orElseThrow(() -> new AssertionError("Live check requires a Dell laptop product."));
        var chennai = warehouses.getAllWarehouses().stream().filter(warehouse ->
                contains(warehouse.getLocation(), "chennai") || contains(warehouse.getName(), "chennai")).findFirst()
                .orElseThrow(() -> new AssertionError("Live check requires a Chennai warehouse."));
        var coimbatore = warehouses.getAllWarehouses().stream().filter(warehouse ->
                contains(warehouse.getLocation(), "coimbatore") || contains(warehouse.getName(), "coimbatore")).findFirst()
                .orElseThrow(() -> new AssertionError("Live check requires a Coimbatore warehouse."));
        var staff = user(UUID.randomUUID() + "@example.com", "ROLE_STAFF");
        long first = controller.create(staff).conversation().id();
        long fresh = controller.create(staff).conversation().id();
        try {
            send(first, "How many Dell laptops are available in Chennai?", staff);
            verify(tools).stock(new ToolArguments.Stock(dell.getId(), chennai.getId()));
            assertEquals(2, controller.open(first, staff).messages().size());
            send(first, "What about Coimbatore?", staff);
            verify(tools).stock(new ToolArguments.Stock(dell.getId(), coimbatore.getId()));
            clearInvocations(tools);
            var clarification = send(fresh, "What about Coimbatore?", staff);
            String text = clarification.messages().get(1).text();
            assertTrue(contains(text, "product") && text.contains("?"), text);
            verify(tools, never()).stock(any());
        } finally {
            controller.delete(first, staff);
            controller.delete(fresh, staff);
        }
    }

    @Test
    void retrievesAndReopensLiveCitationsForDocumentOnlyAndHybridQuestions() {
        var staff = user(UUID.randomUUID() + "@example.com", "ROLE_STAFF");
        long id = controller.create(staff).conversation().id();
        try {
            var document = send(id, "According to the warehouse manual, what should I check before dispatching a transfer?", staff);
            var sources = document.messages().get(1).sources();
            assertFalse(sources.isEmpty());
            assertEquals(sources, controller.open(id, staff).messages().get(1).sources());
            for (var source : sources) {
                assertEquals(200, controller.document(source.document()).getStatusCode().value());
            }
            var hybrid = send(id, "Which products are low in Chennai and what is the replenishment procedure?", staff);
            verify(tools, atLeastOnce()).lowStock(any());
            assertFalse(hybrid.messages().get(3).sources().isEmpty(), hybrid.messages().get(3).text());
        } finally {
            controller.delete(id, staff);
        }
    }

    private ChatStore.View send(long id, String question, Authentication authentication) {
        return controller.send(id, new AssistantController.Question(question), authentication);
    }

    private static boolean contains(String text, String search) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(search);
    }
}
