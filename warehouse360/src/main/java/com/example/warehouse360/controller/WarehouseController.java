package com.example.warehouse360.controller;

import com.example.warehouse360.dto.WarehouseDTO;
import com.example.warehouse360.entity.Warehouse;
import com.example.warehouse360.service.WarehouseService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/warehouses")
public class WarehouseController {

    private final WarehouseService warehouseService;

    public WarehouseController(
            WarehouseService warehouseService) {

        this.warehouseService = warehouseService;
    }

    // 1. Create warehouse
    // POST http://localhost:8082/api/warehouses
    @PostMapping
    public ResponseEntity<Warehouse> createWarehouse(
            @Valid @RequestBody WarehouseDTO dto) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(warehouseService.createWarehouse(dto));
    }

    // 2. Get all warehouses
    // GET http://localhost:8082/api/warehouses
    @GetMapping
    public List<Warehouse> getAllWarehouses() {

        return warehouseService.getAllWarehouses();
    }

    // 3. Get warehouse by ID
    // GET http://localhost:8082/api/warehouses/1
    @GetMapping("/{id}")
    public Warehouse getWarehouseById(
            @PathVariable Long id) {

        return warehouseService.getWarehouseById(id);
    }

    // 4. Update warehouse
    // PUT http://localhost:8082/api/warehouses/1
    @PutMapping("/{id}")
    public Warehouse updateWarehouse(
            @PathVariable Long id,
            @Valid @RequestBody WarehouseDTO dto) {

        return warehouseService.updateWarehouse(id, dto);
    }

    // 5. Delete warehouse
    // DELETE http://localhost:8082/api/warehouses/1
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteWarehouse(
            @PathVariable Long id) {

        warehouseService.deleteWarehouse(id);

        return ResponseEntity.ok(
                "Warehouse deleted successfully!");
    }

    // 6. Search warehouses by location
    // GET http://localhost:8082/api/warehouses/search?location=Chennai
    @GetMapping("/search")
    public List<Warehouse> searchWarehouses(
            @RequestParam String location) {

        return warehouseService.searchByLocation(location);
    }
}