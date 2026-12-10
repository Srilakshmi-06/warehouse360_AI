package com.example.warehouse360.service;

import com.example.warehouse360.dto.WarehouseDTO;
import com.example.warehouse360.entity.Warehouse;
import com.example.warehouse360.enums.WarehouseStatus;
import com.example.warehouse360.repository.WarehouseRepository;
import com.example.warehouse360.repository.InventoryRepository;
import com.example.warehouse360.exception.*;
import com.example.warehouse360.repository.StockTransferRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;
    private final InventoryRepository inventoryRepository;
    private final StockTransferRepository transferRepository;

    public WarehouseService(
        WarehouseRepository warehouseRepository,
        InventoryRepository inventoryRepository,
        StockTransferRepository transferRepository) {

        this.warehouseRepository = warehouseRepository;
        this.inventoryRepository = inventoryRepository;
        this.transferRepository = transferRepository;
    }

    // Create warehouse
    @Transactional
    public Warehouse createWarehouse(WarehouseDTO dto) {

        if (warehouseRepository.existsByWarehouseCode(
                dto.getWarehouseCode())) {

            throw new DuplicateResourceException(
                    "Warehouse code already exists");
        }

        Warehouse warehouse = new Warehouse();

        mapWarehouse(dto, warehouse);

        return warehouseRepository.save(warehouse);
    }

    // Get all warehouses
    public List<Warehouse> getAllWarehouses() {

        return warehouseRepository.findAll();
    }

    // Get warehouse by ID
    public Warehouse getWarehouseById(Long id) {

        return warehouseRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found with ID: " + id));
    }

    // Update warehouse
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Warehouse updateWarehouse(
            Long id, WarehouseDTO dto) {

        Warehouse warehouse = warehouseRepository
        .findByIdForUpdate(id)
        .orElseThrow(() ->
                new ResourceNotFoundException(
                        "Warehouse not found"));

        long occupied = inventoryRepository
                .getTotalStockByWarehouse(id);

        long incoming = inventoryRepository
                .getTotalIncomingByWarehouse(id);

        if (dto.getCapacity() < occupied + incoming) {

            throw new InvalidOperationException(
                    "Capacity cannot be less than occupied and incoming stock: "
                            + (occupied + incoming));
        }

        if (!warehouse.getWarehouseCode()
                .equalsIgnoreCase(dto.getWarehouseCode())
                && warehouseRepository.existsByWarehouseCode(
                        dto.getWarehouseCode())) {

            throw new DuplicateResourceException(
                    "Warehouse code already exists");
        }

        mapWarehouse(dto, warehouse);

        return warehouseRepository.save(warehouse);
    }

    // Delete warehouse
    @Transactional
    public void deleteWarehouse(Long id) {

        Warehouse warehouse = warehouseRepository
                .findByIdForUpdate(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Warehouse not found"));

        if (inventoryRepository.existsByWarehouseId(id)) {

            throw new InvalidOperationException(
                    "Cannot delete warehouse with inventory records");
        }

        if (transferRepository
                .existsBySourceWarehouseIdOrDestinationWarehouseId(
                        id, id)) {

            throw new InvalidOperationException(
                    "Cannot delete warehouse with transfer history");
        }

        warehouseRepository.delete(warehouse);
    }

    // Search warehouses by location
    public List<Warehouse> searchByLocation(String location) {

        return warehouseRepository
                .findByLocationIgnoreCase(location);
    }

    // Convert DTO data into Entity
    private void mapWarehouse(
            WarehouseDTO dto, Warehouse warehouse) {

        warehouse.setWarehouseCode(dto.getWarehouseCode());
        warehouse.setName(dto.getName());
        warehouse.setLocation(dto.getLocation());
        warehouse.setAddress(dto.getAddress());
        warehouse.setCapacity(dto.getCapacity());
        warehouse.setContactNumber(dto.getContactNumber());

        if (dto.getStatus() != null) {
            warehouse.setStatus(dto.getStatus());
        } else if (warehouse.getStatus() == null) {
            warehouse.setStatus(WarehouseStatus.ACTIVE);
        }
    }
}