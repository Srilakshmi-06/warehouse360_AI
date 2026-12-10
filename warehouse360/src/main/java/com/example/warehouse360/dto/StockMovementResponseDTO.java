package com.example.warehouse360.dto;

import lombok.*;

import java.time.LocalDateTime;

import com.example.warehouse360.enums.MovementType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockMovementResponseDTO {

    private Long id;

    private Long inventoryId;

    private Long warehouseId;
    private String warehouseName;

    private Long productId;
    private String productName;
    private String sku;

    private MovementType movementType;

    private Integer quantity;
    private Integer previousQuantity;
    private Integer currentQuantity;

    private String remarks;

    private LocalDateTime movementDate;
}