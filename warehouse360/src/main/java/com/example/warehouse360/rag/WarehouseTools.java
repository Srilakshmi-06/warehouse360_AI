package com.example.warehouse360.rag;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.enums.TransferStatus;
import com.example.warehouse360.exception.InvalidOperationException;
import com.example.warehouse360.exception.ResourceNotFoundException;
import com.example.warehouse360.service.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import java.util.*;

import static com.example.warehouse360.rag.ToolArguments.*;

@Component
class WarehouseTools {
    private final InventoryService inventory;
    private final WarehouseService warehouses;
    private final ProductService products;
    private final StockMovementService movements;
    private final StockTransferService transfers;

    WarehouseTools(InventoryService inventory, WarehouseService warehouses, ProductService products,
                   StockMovementService movements, StockTransferService transfers) {
        this.inventory = inventory;
        this.warehouses = warehouses;
        this.products = products;
        this.movements = movements;
        this.transfers = transfers;
    }

    Object warehouses(Catalog args) {
        return limit(warehouses.getAllWarehouses().stream()
                .filter(row -> matches(args.query(), row.getName(), row.getLocation())).toList());
    }

    Object products(Catalog args) {
        return limit(products.getAllProducts().stream()
                .filter(row -> matches(args.query(), row.getName(), row.getSku())).toList());
    }

    Object stock(Stock args) {
        return inventory.getByProduct(args.productId()).stream()
                .filter(row -> row.getWarehouseId().equals(args.warehouseId())).findFirst()
                .<Object>map(row -> row).orElseGet(() -> Map.of("inventoryRecordExists", false));
    }

    Object warehouseInventory(Warehouse args) { return limit(inventory.getByWarehouse(args.warehouseId())); }
    Object compare(Product args) { return limit(inventory.getByProduct(args.productId())); }

    Object lowStock(OptionalWarehouse args) {
        return limit(inventory.getLowStockItems().stream()
                .filter(row -> args.warehouseId() == null || args.warehouseId().equals(row.getWarehouseId()))
                .toList());
    }

    Object value(Empty args) { return Map.of("totalInventoryValue", inventory.getTotalInventoryValue()); }

    Object movements(OptionalWarehouse args) {
        return limit(args.warehouseId() == null ? movements.getAllMovements()
                : movements.getByWarehouse(args.warehouseId()));
    }

    Object transfers(Transfers args) {
        return limit(args.status() == null ? transfers.getAllTransfers() : transfers.getByStatus(args.status()));
    }

    static boolean permitted(Authentication user, boolean adminOnly) {
        return user != null && user.isAuthenticated() && user.getAuthorities().stream()
                .anyMatch(role -> role.getAuthority().equals("ROLE_ADMIN")
                        || (!adminOnly && role.getAuthority().equals("ROLE_STAFF")));
    }

    String stockPreview(StockChange args) {
        var row = inventory.getInventoryById(args.inventoryId());
        return args.quantity() + " units of " + row.getProductName() + " (" + row.getSku() + ") at "
                + row.getWarehouseName() + remarks(args.remarks());
    }

    String reorderPreview(Reorder args) {
        var row = inventory.getInventoryById(args.inventoryId());
        return row.getProductName() + " (" + row.getSku() + ") at " + row.getWarehouseName()
                + " to " + args.reorderLevel() + " units";
    }

    String requestPreview(RequestTransfer args) {
        if (args.sourceWarehouseId().equals(args.destinationWarehouseId())) {
            throw new InvalidOperationException("Choose different source and destination warehouses.");
        }
        var product = products.getProductById(args.productId());
        return args.quantity() + " units of " + product.getName() + " (" + product.getSku() + ") from "
                + warehouses.getWarehouseById(args.sourceWarehouseId()).getName() + " to "
                + warehouses.getWarehouseById(args.destinationWarehouseId()).getName() + ". Reason: " + args.reason();
    }

    String approvePreview(ApproveTransfer args) {
        var row = transfers.getTransferById(args.transferId());
        if (row.getStatus() != TransferStatus.REQUESTED) {
            throw new InvalidOperationException("Only requested transfers can be approved.");
        }
        return row.getTransferCode() + ", " + row.getQuantity() + " units of " + row.getProductName()
                + " from " + row.getSourceWarehouseName() + " to " + row.getDestinationWarehouseName()
                + remarks(args.remarks());
    }

    Object stockIn(StockChange args) {
        return inventory.stockIn(args.inventoryId(), new StockUpdateDTO(args.quantity(), args.remarks()));
    }

    Object stockOut(StockChange args) {
        return inventory.stockOut(args.inventoryId(), new StockUpdateDTO(args.quantity(), args.remarks()));
    }

    Object reorder(Reorder args) { return inventory.updateReorderLevel(args.inventoryId(), args.reorderLevel()); }

    Object request(RequestTransfer args) {
        return transfers.createTransfer(new StockTransferDTO(args.sourceWarehouseId(), args.destinationWarehouseId(),
                args.productId(), args.quantity(), args.reason()));
    }

    Object approve(ApproveTransfer args) {
        return transfers.approveTransfer(args.transferId(), new TransferActionDTO(args.remarks()));
    }

    private static boolean matches(String query, String... fields) {
        return query == null || Arrays.stream(fields).filter(Objects::nonNull)
                .anyMatch(field -> field.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT)));
    }

    private static Map<String, Object> limit(List<?> rows) {
        return Map.of("items", rows.stream().limit(50).toList(), "total", rows.size(), "truncated", rows.size() > 50);
    }

    private static String remarks(String remarks) {
        return remarks == null || remarks.isBlank() ? "" : ". Remarks: " + remarks;
    }
}
