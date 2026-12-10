package com.example.warehouse360.dto;

import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockTransferDTO {

    @NotNull(message = "Source warehouse is required")
    @Positive
    private Long sourceWarehouseId;

    @NotNull(message = "Destination warehouse is required")
    @Positive
    private Long destinationWarehouseId;

    @NotNull(message = "Product ID is required")
    @Positive
    private Long productId;

    @NotNull(message = "Quantity is required")
    @Positive(message = "Quantity must be greater than zero")
    private Integer quantity;

    @NotBlank(message = "Transfer reason is required")
    @Size(max = 500)
    private String reason;
}