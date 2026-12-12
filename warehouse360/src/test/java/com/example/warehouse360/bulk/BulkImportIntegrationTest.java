package com.example.warehouse360.bulk;

import com.example.warehouse360.dto.StockUpdateDTO;
import com.example.warehouse360.repository.InventoryRepository;
import com.example.warehouse360.repository.ProductRepository;
import com.example.warehouse360.repository.WarehouseRepository;
import com.example.warehouse360.service.InventoryService;
import com.example.warehouse360.service.StockMovementService;
import com.example.warehouse360.enums.MovementType;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.jpa.show-sql=false")
class BulkImportIntegrationTest {
    @Autowired BulkImportService imports;
    @Autowired BulkImportJobs jobs;
    @Autowired WarehouseRepository warehouses;
    @Autowired ProductRepository products;
    @Autowired InventoryRepository inventory;
    @Autowired InventoryService stock;
    @Autowired StockMovementService movements;
    @Autowired JdbcTemplate jdbc;
    @Autowired WebApplicationContext context;
    @Autowired @Qualifier("springSecurityFilterChain") Filter security;

    @Test
    void catalogInventoryAndAdjustmentsUseTheExistingAuditWorkflow() {
        String owner = UUID.randomUUID() + "@example.test";
        String code = "IMPORT-W-" + UUID.randomUUID();
        String sku = "IMPORT-S-" + UUID.randomUUID();
        try {
            var warehouse = preview(owner, ImportKind.WAREHOUSES,
                    code + ",Test warehouse,Test city,,100,,ACTIVE");
            assertFalse(warehouses.existsByWarehouseCode(code));
            assertEquals(409, assertThrows(ResponseStatusException.class,
                    () -> imports.advance(owner, warehouse.id(), 0)).getStatusCode().value());
            apply(owner, warehouse);
            assertEquals(1, imports.preview(owner, ImportKind.WAREHOUSES,
                    csv(ImportKind.WAREHOUSES, code + ",Ignored,Test city,,999,,ACTIVE")).duplicates());
            // Keep ownership cleanup scoped to this test's unique email.
            apply(owner, preview(owner, ImportKind.PRODUCTS,
                    sku + ",Test product,,OTHER,120.50,units,ACTIVE"));
            var invalid = preview(owner, ImportKind.INVENTORY, code + ",MISSING-SKU,10,");
            assertEquals(1, invalid.invalidRows());
            assertEquals(2, invalid.errors().get(0).row());
            assertEquals("sku", invalid.errors().get(0).column());
            assertTrue(imports.errorCsv(owner, invalid.id()).contains("Product SKU was not found"));
            assertThrows(ResponseStatusException.class, () -> imports.confirm(owner, invalid.id()));
            assertEquals(404, assertThrows(ResponseStatusException.class,
                    () -> imports.get("other@example.test", invalid.id())).getStatusCode().value());

            apply(owner, preview(owner, ImportKind.INVENTORY, code + "," + sku + ",20,6"));
            Long warehouseId = warehouses.findByWarehouseCodeIgnoreCase(code).orElseThrow().getId();
            Long productId = products.findBySkuIgnoreCase(sku).orElseThrow().getId();
            Long inventoryId = inventory.findByWarehouseIdAndProductId(warehouseId, productId).orElseThrow().getId();
            assertEquals(20, stock.getInventoryById(inventoryId).getQuantity());
            assertEquals(6, stock.getInventoryById(inventoryId).getReorderLevel());
            assertEquals(List.of(MovementType.STOCK_IN),
                    movements.getByInventory(inventoryId).stream().map(item -> item.getMovementType()).toList());

            var adjustment = preview(owner, ImportKind.ADJUSTMENTS, code + "," + sku + ",-3,Count correction");
            assertTrue(adjustment.rows().get(0).details().contains("17"));
            apply(owner, adjustment);
            imports.confirm(owner, adjustment.id());
            imports.advance(owner, adjustment.id(), 0);
            assertEquals(17, stock.getInventoryById(inventoryId).getQuantity());
            assertEquals(2, movements.getByInventory(inventoryId).size());

            var stale = preview(owner, ImportKind.ADJUSTMENTS, code + "," + sku + ",5,Stale preview");
            stock.stockIn(inventoryId, new StockUpdateDTO(1, "Concurrent stock-in fixture"));
            var finished = apply(owner, stale);
            assertEquals(1, finished.failed());
            assertEquals(18, stock.getInventoryById(inventoryId).getQuantity());
            assertTrue(imports.errorCsv(owner, stale.id()).contains("Stock changed after validation"));
        } finally {
            jdbc.update("delete from bulk_import_jobs where owner_email = ?", owner);
            jdbc.update("delete m from stock_movements m join inventory i on i.id=m.inventory_id join warehouses w on w.id=i.warehouse_id where w.warehouse_code=?", code);
            jdbc.update("delete i from inventory i join warehouses w on w.id=i.warehouse_id where w.warehouse_code=?", code);
            jdbc.update("delete from products where sku=?", sku);
            jdbc.update("delete from warehouses where warehouse_code=?", code);
        }
    }

    @Test
    void onlyAdminsCanAccessTemplatesAndPreviewThroughHttp() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(security).build();
        String path = "/api/bulk-import";
        var admin = session("ADMIN");
        var staff = session("STAFF");
        mvc.perform(get(path + "/templates/ADJUSTMENTS")).andExpect(status().isUnauthorized());
        mvc.perform(get(path + "/templates/ADJUSTMENTS").session(staff)).andExpect(status().isForbidden());
        mvc.perform(get(path + "/templates/ADJUSTMENTS").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"-2\"")));
        var response = mvc.perform(get("/api/auth/csrf").session(admin)).andReturn().getResponse();
        var csrf = tools.jackson.databind.json.JsonMapper.shared().readTree(response.getContentAsString());
        var filename = "test.csv";
        var file = new org.springframework.mock.web.MockMultipartFile("file", filename, "text/csv",
                csv(ImportKind.WAREHOUSES, "HTTP-PREVIEW,Test warehouse,Test city,,50,,ACTIVE"));
        var result = mvc.perform(multipart(path + "/preview/WAREHOUSES").file(file).session(admin)
                        .header(csrf.path("headerName").asText(), csrf.path("token").asText()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ready").value(1)).andReturn();
        var id = tools.jackson.databind.json.JsonMapper.shared()
                .readTree(result.getResponse().getContentAsString()).path("id").asText();
        try {
            mvc.perform(get(path + "/" + id).session(staff)).andExpect(status().isForbidden());
            mvc.perform(get(path + "/" + id).session(session("ADMIN"))).andExpect(status().isNotFound());
            mvc.perform(post(path + "/" + id + "/confirm").session(admin)).andExpect(status().isForbidden());
        } finally {
            jobs.deleteById(id);
        }
    }

    @Test
    void parsesExcelUtf8BomQuotedFieldsAndPhysicalRowNumbers() {
        var rows = ImportCsv.parse("\uFEFFname,remarks\r\nÉtage,\"comma, and \"\"quote\"\"\r\nline\"\r\nNext,ok"
                .getBytes(StandardCharsets.UTF_8));
        assertEquals(List.of("Étage", "comma, and \"quote\"\nline"), rows.get(1).cells());
        assertEquals(4, rows.get(2).line());
        assertThrows(ResponseStatusException.class, () -> ImportCsv.parse(new byte[]{(byte) 0xff}));
    }

    @Test
    void reportsProgressAndDoesNotReapplyRetriedBatches() {
        String owner = UUID.randomUUID() + "@example.test";
        String prefix = "BULK-BATCH-" + UUID.randomUUID() + "-";
        var rows = java.util.stream.IntStream.rangeClosed(1, 21)
                .mapToObj(n -> prefix + n + ",Batch test product,,OTHER,12.50,units,ACTIVE")
                .collect(java.util.stream.Collectors.joining("\r\n"));
        try {
            var preview = preview(owner, ImportKind.PRODUCTS, rows);
            imports.confirm(owner, preview.id());
            var initial = imports.advance(owner, preview.id(), 0);
            assertEquals(BulkImportJob.State.RUNNING, initial.state());
            assertEquals(20, initial.processed());
            assertEquals(20, imports.advance(owner, preview.id(), 0).applied());
            var complete = imports.advance(owner, preview.id(), initial.processed());
            assertEquals(BulkImportJob.State.COMPLETE, complete.state());
            assertEquals(21, complete.applied());
            assertEquals(21, imports.advance(owner, preview.id(), initial.processed()).applied());
        } finally {
            jdbc.update("delete from bulk_import_jobs where owner_email = ?", owner);
            jdbc.update("delete from products where sku like ?", prefix + "%");
        }
    }

    private BulkImportService.View preview(String owner, ImportKind kind, String row) {
        return imports.preview(owner, kind, csv(kind, row));
    }

    private BulkImportService.View apply(String owner, BulkImportService.View view) {
        var confirmed = imports.confirm(owner, view.id());
        return imports.advance(owner, view.id(), confirmed.processed());
    }

    private static byte[] csv(ImportKind kind, String row) {
        return (String.join(",", kind.headers) + "\r\n" + row + "\r\n").getBytes(StandardCharsets.UTF_8);
    }

    private static MockHttpSession session(String role) {
        var session = new MockHttpSession();
        var auth = UsernamePasswordAuthenticationToken.authenticated(UUID.randomUUID() + "@example.test", "",
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, new SecurityContextImpl(auth));
        return session;
    }
}
