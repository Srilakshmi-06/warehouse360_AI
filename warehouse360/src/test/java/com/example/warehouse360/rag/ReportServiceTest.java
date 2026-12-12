package com.example.warehouse360.rag;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.entity.*;
import com.example.warehouse360.enums.ProductCategory;
import com.example.warehouse360.service.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static com.example.warehouse360.rag.ReportQuery.Kind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReportServiceTest {
    private final InventoryService inventory = mock(InventoryService.class);
    private final WarehouseService warehouses = mock(WarehouseService.class);
    private final ProductService products = mock(ProductService.class);
    private final StockMovementService movements = mock(StockMovementService.class);
    private final ReportService service = new ReportService(inventory, warehouses, products, movements,
            mock(StockTransferService.class));

    @Test
    void chartAndCsvUseTheSameFilteredStockTotals() {
        catalog();
        when(inventory.getAllInventory()).thenReturn(List.of(stock(1, "Chennai", 7, 35, 20),
                stock(2, "Coimbatore", 7, 4, 10)));
        var report = service.generate(new ReportQuery(STOCK_BY_WAREHOUSE, List.of(1L, 2L), 7L,
                ProductCategory.ELECTRONICS, null, null));
        assertEquals(new BigDecimal("39"), report.totals().get("Available units"));
        assertEquals(report.rows(), report.preview().chartRows());
        assertTrue(report.csv().contains("\"Chennai\",\"35\""));
        assertTrue(report.csv().contains("\"Coimbatore\",\"4\""));
        when(inventory.getAllInventory()).thenReturn(List.of());
        assertTrue(service.generate(new ReportQuery(LOW_STOCK, null, null, null, null, null)).rows().isEmpty());
    }

    @Test
    void recommendationsUseAvailableStockAndSourceThreshold() {
        catalog();
        when(inventory.getAllInventory()).thenReturn(List.of(stock(1, "Chennai", 7, 35, 20),
                stock(2, "Coimbatore", 7, 4, 10)));
        var report = service.generate(new ReportQuery(REPLENISHMENT, List.of(2L), null, null, null, null));
        var row = report.rows().get(0);
        assertEquals(6L, row.get(6));
        assertEquals("Chennai", row.get(7));
        assertEquals(35, row.get(8));
    }

    @Test
    void dailyTrendIncludesZeroDaysAndUsesRecordedDeltas() {
        catalog();
        var record = new StockMovementResponseDTO();
        record.setMovementDate(LocalDateTime.parse("2026-12-11T09:00:00"));
        record.setWarehouseId(1L);
        record.setProductId(7L);
        record.setPreviousQuantity(20);
        record.setCurrentQuantity(12);
        when(movements.getByDateRange(any(), any())).thenReturn(List.of(record));
        var report = service.generate(new ReportQuery(MOVEMENTS_OVER_TIME, null, null, null, "2026-12-10", "2026-12-12"));
        assertEquals(List.of("2026-12-10", 0L, 0L, 0L), report.rows().get(0));
        assertEquals(List.of("2026-12-11", 0L, 8L, 1L), report.rows().get(1));
        assertEquals(new BigDecimal("8"), report.totals().get("Units removed"));
        assertEquals("line", report.chart().type());
    }

    @Test
    void csvEscapesCommaQuotesNewlinesAndFormulaCells() {
        var report = new ReportSnapshot(java.util.UUID.randomUUID(), "Test",
                new ReportQuery(LOW_STOCK, null, null, null, null, null), java.time.Instant.now(), "",
                List.of("Text", "Units"), List.of(List.of(" =SUM(1,2)", -4), List.of("a,\"b\"\nline", 3)), null, "");
        assertEquals("\uFEFF\"Text\",\"Units\"\r\n\"' =SUM(1,2)\",\"-4\"\r\n\"a,\"\"b\"\"\nline\",\"3\"\r\n", report.csv());
    }

    private void catalog() {
        var product = new Product();
        product.setId(7L);
        product.setName("Dell laptop");
        product.setCategory(ProductCategory.ELECTRONICS);
        when(products.getAllProducts()).thenReturn(List.of(product));
        when(warehouses.getAllWarehouses()).thenReturn(List.of(warehouse(1, "Chennai"), warehouse(2, "Coimbatore")));
    }

    private static Warehouse warehouse(long id, String name) {
        var warehouse = new Warehouse();
        warehouse.setId(id);
        warehouse.setName(name);
        return warehouse;
    }

    private static InventoryResponseDTO stock(long warehouseId, String name, long product, int available, int threshold) {
        var item = new InventoryResponseDTO();
        item.setWarehouseId(warehouseId);
        item.setWarehouseName(name);
        item.setProductId(product);
        item.setProductName("Dell laptop");
        item.setSku("DELL");
        item.setQuantity(available + 5);
        item.setReservedQuantity(5);
        item.setIncomingQuantity(0);
        item.setAvailableQuantity(available);
        item.setReorderLevel(threshold);
        item.setLowStock(available <= threshold);
        return item;
    }
}
