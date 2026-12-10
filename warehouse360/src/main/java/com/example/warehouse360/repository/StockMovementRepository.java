package com.example.warehouse360.repository;

import com.example.warehouse360.entity.StockMovement;
import com.example.warehouse360.enums.MovementType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockMovementRepository
        extends JpaRepository<StockMovement, Long> {

    List<StockMovement>
        findAllByOrderByMovementDateDesc();

    List<StockMovement>
        findByInventoryIdOrderByMovementDateDesc(
                Long inventoryId);

    List<StockMovement>
        findByInventoryWarehouseIdOrderByMovementDateDesc(
                Long warehouseId);

    List<StockMovement>
        findByInventoryProductIdOrderByMovementDateDesc(
                Long productId);

    List<StockMovement>
        findByMovementTypeOrderByMovementDateDesc(
                MovementType movementType);

    List<StockMovement>
        findByMovementDateBetweenOrderByMovementDateDesc(
                LocalDateTime startDate,
                LocalDateTime endDate);
}