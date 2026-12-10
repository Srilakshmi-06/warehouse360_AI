package com.example.warehouse360.dto;

import lombok.*;

import java.time.LocalDateTime;

import com.example.warehouse360.enums.TransferStatus;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockTransferResponseDTO {

    private Long id;
    private String transferCode;

    private Long sourceWarehouseId;
    private String sourceWarehouseName;

    private Long destinationWarehouseId;
    private String destinationWarehouseName;

    private Long productId;
    private String productName;
    private String sku;

    private Integer quantity;

    private TransferStatus status;

    private String reason;
    private String remarks;

    private LocalDateTime requestedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime dispatchedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime rejectedAt;
}