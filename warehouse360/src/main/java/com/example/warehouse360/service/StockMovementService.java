package com.example.warehouse360.service;

import com.example.warehouse360.dto.StockMovementResponseDTO;
import com.example.warehouse360.entity.Inventory;
import com.example.warehouse360.entity.StockMovement;
import com.example.warehouse360.enums.MovementType;
import com.example.warehouse360.repository.StockMovementRepository;
import com.example.warehouse360.exception.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class StockMovementService {

    private final StockMovementRepository movementRepository;

    public StockMovementService(
            StockMovementRepository movementRepository) {

        this.movementRepository = movementRepository;
    }

    // 1. Record stock movement
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordMovement(
            Inventory inventory,
            MovementType movementType,
            Integer quantity,
            Integer previousQuantity,
            Integer currentQuantity,
            String remarks) {

        StockMovement movement = new StockMovement();

        movement.setInventory(inventory);
        movement.setMovementType(movementType);
        movement.setQuantity(quantity);
        movement.setPreviousQuantity(previousQuantity);
        movement.setCurrentQuantity(currentQuantity);
        movement.setRemarks(remarks);

        movementRepository.save(movement);
    }

    // 2. Get all movements
    @Transactional(readOnly = true)
    public List<StockMovementResponseDTO> getAllMovements() {

        return movementRepository
                .findAllByOrderByMovementDateDesc()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 3. Get movement by ID
    @Transactional(readOnly = true)
    public StockMovementResponseDTO getMovementById(Long id) {

        StockMovement movement = movementRepository
                .findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Stock movement not found"));

        return mapToResponse(movement);
    }

    // 4. Get inventory movement history
    @Transactional(readOnly = true)
    public List<StockMovementResponseDTO> getByInventory(
            Long inventoryId) {

        return movementRepository
                .findByInventoryIdOrderByMovementDateDesc(
                        inventoryId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 5. Get warehouse movement history
    @Transactional(readOnly = true)
    public List<StockMovementResponseDTO> getByWarehouse(
            Long warehouseId) {

        return movementRepository
                .findByInventoryWarehouseIdOrderByMovementDateDesc(
                        warehouseId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 6. Get product movement history
    @Transactional(readOnly = true)
    public List<StockMovementResponseDTO> getByProduct(
            Long productId) {

        return movementRepository
                .findByInventoryProductIdOrderByMovementDateDesc(
                        productId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 7. Filter by movement type
    @Transactional(readOnly = true)
    public List<StockMovementResponseDTO> getByType(
            MovementType movementType) {

        return movementRepository
                .findByMovementTypeOrderByMovementDateDesc(
                        movementType)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // 8. Filter by date range
    @Transactional(readOnly = true)
    public List<StockMovementResponseDTO> getByDateRange(
            LocalDateTime startDate,
            LocalDateTime endDate) {

        if (startDate.isAfter(endDate)) {
            throw new InvalidOperationException(
                    "Start date cannot be after end date");
        }

        return movementRepository
                .findByMovementDateBetweenOrderByMovementDateDesc(
                        startDate, endDate)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Convert entity into DTO
    private StockMovementResponseDTO mapToResponse(
            StockMovement movement) {

        Inventory inventory = movement.getInventory();

        StockMovementResponseDTO response =
                new StockMovementResponseDTO();

        response.setId(movement.getId());

        response.setInventoryId(inventory.getId());

        response.setWarehouseId(
                inventory.getWarehouse().getId());

        response.setWarehouseName(
                inventory.getWarehouse().getName());

        response.setProductId(
                inventory.getProduct().getId());

        response.setProductName(
                inventory.getProduct().getName());

        response.setSku(
                inventory.getProduct().getSku());

        response.setMovementType(
                movement.getMovementType());

        response.setQuantity(movement.getQuantity());

        response.setPreviousQuantity(
                movement.getPreviousQuantity());

        response.setCurrentQuantity(
                movement.getCurrentQuantity());

        response.setRemarks(movement.getRemarks());

        response.setMovementDate(
                movement.getMovementDate());

        return response;
    }
}