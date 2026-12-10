package com.example.warehouse360.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InventoryResponseDTO {

    private Long id;

    private Long warehouseId;
    private String warehouseName;

    private Long productId;
    private String productName;
    private String sku;

    private Integer quantity;
    private Integer reorderLevel;

    private BigDecimal unitPrice;
    private BigDecimal inventoryValue;

    private boolean lowStock;

    private LocalDateTime lastUpdated;

    private Integer reservedQuantity;

    private Integer availableQuantity;

    private Integer incomingQuantity;
}