package com.example.warehouse360.controller;

import com.example.warehouse360.dto.StockMovementResponseDTO;
import com.example.warehouse360.enums.MovementType;
import com.example.warehouse360.service.StockMovementService;

import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/stock-movements")
public class StockMovementController {

    private final StockMovementService movementService;

    public StockMovementController(
            StockMovementService movementService) {

        this.movementService = movementService;
    }

    // 1. Get all stock movements
    @GetMapping
    public List<StockMovementResponseDTO> getAllMovements() {

        return movementService.getAllMovements();
    }

    // 2. Get movement by ID
    @GetMapping("/{id}")
    public StockMovementResponseDTO getMovementById(
            @PathVariable Long id) {

        return movementService.getMovementById(id);
    }

    // 3. Get inventory movement history
    @GetMapping("/inventory/{inventoryId}")
    public List<StockMovementResponseDTO> getByInventory(
            @PathVariable Long inventoryId) {

        return movementService.getByInventory(inventoryId);
    }

    // 4. Get warehouse movement history
    @GetMapping("/warehouse/{warehouseId}")
    public List<StockMovementResponseDTO> getByWarehouse(
            @PathVariable Long warehouseId) {

        return movementService.getByWarehouse(warehouseId);
    }

    // 5. Get product movement history
    @GetMapping("/product/{productId}")
    public List<StockMovementResponseDTO> getByProduct(
            @PathVariable Long productId) {

        return movementService.getByProduct(productId);
    }

    // 6. Filter by movement type
    @GetMapping("/type/{movementType}")
    public List<StockMovementResponseDTO> getByType(
            @PathVariable MovementType movementType) {

        return movementService.getByType(movementType);
    }

    // 7. Filter by date range
    @GetMapping("/date-range")
    public List<StockMovementResponseDTO> getByDateRange(

            @RequestParam
            @DateTimeFormat(
                iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime startDate,

            @RequestParam
            @DateTimeFormat(
                iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime endDate) {

        return movementService.getByDateRange(
                startDate, endDate);
    }
}