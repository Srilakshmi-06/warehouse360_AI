package com.example.warehouse360.controller;

import com.example.warehouse360.dto.*;
import com.example.warehouse360.service.InventoryService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(
            InventoryService inventoryService) {

        this.inventoryService = inventoryService;
    }

    // 1. Create inventory
    @PostMapping
    public ResponseEntity<InventoryResponseDTO> createInventory(
            @Valid @RequestBody InventoryDTO dto) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(inventoryService.createInventory(dto));
    }

    // 2. Get all inventory
    @GetMapping
    public List<InventoryResponseDTO> getAllInventory() {

        return inventoryService.getAllInventory();
    }

    // 3. Get inventory by ID
    @GetMapping("/{id}")
    public InventoryResponseDTO getInventoryById(
            @PathVariable Long id) {

        return inventoryService.getInventoryById(id);
    }

    // 4. Get warehouse-wise inventory
    @GetMapping("/warehouse/{warehouseId}")
    public List<InventoryResponseDTO> getByWarehouse(
            @PathVariable Long warehouseId) {

        return inventoryService.getByWarehouse(warehouseId);
    }

    // 5. Get product-wise inventory
    @GetMapping("/product/{productId}")
    public List<InventoryResponseDTO> getByProduct(
            @PathVariable Long productId) {

        return inventoryService.getByProduct(productId);
    }

    // 6. Stock IN
    @PostMapping("/{id}/stock-in")
    public InventoryResponseDTO stockIn(
            @PathVariable Long id,
            @Valid @RequestBody StockUpdateDTO dto) {

        return inventoryService.stockIn(id, dto);
    }

    // 7. Stock OUT
    @PostMapping("/{id}/stock-out")
    public InventoryResponseDTO stockOut(
            @PathVariable Long id,
            @Valid @RequestBody StockUpdateDTO dto) {

        return inventoryService.stockOut(id, dto);
    }

    @PatchMapping("/{id}/reorder-level")
    public InventoryResponseDTO updateReorderLevel(
            @PathVariable Long id,
            @Valid @RequestBody ReorderLevelDTO dto) {
        return inventoryService.updateReorderLevel(id, dto.reorderLevel());
    }

    // 8. Get low-stock items
    @GetMapping("/low-stock")
    public List<InventoryResponseDTO> getLowStockItems() {

        return inventoryService.getLowStockItems();
    }

    // 9. Get total inventory value
    @GetMapping("/total-value")
    public Map<String, BigDecimal> getTotalInventoryValue() {

        return Map.of(
                "totalInventoryValue",
                inventoryService.getTotalInventoryValue());
    }
}