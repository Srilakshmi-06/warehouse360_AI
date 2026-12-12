package com.example.warehouse360.rag;

import com.example.warehouse360.enums.ProductCategory;
import jakarta.validation.constraints.*;
import java.util.List;
import static com.example.warehouse360.rag.ToolArguments.Description;

record ReportQuery(
        @Description("Dataset to generate") @NotNull Kind kind,
        @Description("Warehouse IDs to include, or omit for all warehouses") @Size(max = 50) List<@NotNull @Positive Long> warehouseIds,
        @Description("Optional product ID from list_products") @Positive Long productId,
        @Description("Optional product category") ProductCategory category,
        @Description("Inclusive start date YYYY-MM-DD for movements or transfers") @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String fromDate,
        @Description("Inclusive end date YYYY-MM-DD for movements or transfers") @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String toDate) {
    enum Kind {
        STOCK_BY_WAREHOUSE, LOW_STOCK, VALUE_BY_WAREHOUSE, VALUE_BY_CATEGORY,
        MOVEMENTS_OVER_TIME, MOVEMENT_RECORDS, TRANSFERS_BY_STATUS, TRANSFER_RECORDS, REPLENISHMENT
    }
}
