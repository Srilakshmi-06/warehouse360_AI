package com.example.warehouse360.rag;

import jakarta.validation.constraints.*;
import java.lang.annotation.*;

final class ToolArguments {
    private ToolArguments() {}

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.RECORD_COMPONENT)
    @interface Description { String value(); }

    record Empty() {}
    record Catalog(@Description("Optional name or SKU for products, or location for warehouses")
                   @Size(min = 1, max = 150) String query) {}
    record Warehouse(@Description("Warehouse ID from list_warehouses") @NotNull @Positive Long warehouseId) {}
    record OptionalWarehouse(@Description("Warehouse ID, or omit for all warehouses") @Positive Long warehouseId) {}
    record Product(@Description("Product ID from list_products") @NotNull @Positive Long productId) {}
    record Stock(@Description("Product ID from list_products") @NotNull @Positive Long productId,
                 @Description("Warehouse ID from list_warehouses") @NotNull @Positive Long warehouseId) {}
    record Transfers(@Description("Optional transfer status") com.example.warehouse360.enums.TransferStatus status) {}
    record Search(@Description("Search query describing the warehouse procedure or policy")
                  @NotBlank @Size(max = 600) String query) {}
    record StockChange(@Description("Inventory record ID returned by check_stock") @NotNull @Positive Long inventoryId,
                       @Description("Number of units to move") @NotNull @Positive Integer quantity,
                       @Description("Optional movement remarks") @Size(max = 500) String remarks) {}
    record Reorder(@Description("Inventory record ID returned by check_stock") @NotNull @Positive Long inventoryId,
                   @Description("New reorder threshold in units") @NotNull @PositiveOrZero Integer reorderLevel) {}
    record RequestTransfer(
            @Description("Source warehouse ID") @NotNull @Positive Long sourceWarehouseId,
            @Description("Destination warehouse ID, different from the source") @NotNull @Positive Long destinationWarehouseId,
            @Description("Product ID") @NotNull @Positive Long productId,
            @Description("Number of units to transfer") @NotNull @Positive Integer quantity,
            @Description("User's reason for the transfer") @NotBlank @Size(max = 500) String reason) {}
    record ApproveTransfer(@Description("ID of the requested transfer") @NotNull @Positive Long transferId,
                           @Description("Optional approval remarks") @Size(max = 500) String remarks) {}
}
