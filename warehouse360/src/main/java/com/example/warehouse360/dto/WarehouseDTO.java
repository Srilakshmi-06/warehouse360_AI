package com.example.warehouse360.dto;

import jakarta.validation.constraints.*;
import lombok.*;
import com.example.warehouse360.enums.WarehouseStatus;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class WarehouseDTO {

    @NotBlank(message = "Warehouse code is required")
    private String warehouseCode;

    @NotBlank(message = "Warehouse name is required")
    private String name;

    @NotBlank(message = "Location is required")
    private String location;

    private String address;

    @NotNull(message = "Capacity is required")
    @Positive(message = "Capacity must be greater than zero")
    private Integer capacity;

    @Pattern(
        regexp = "^[0-9]{10}$",
        message = "Contact number must contain 10 digits"
    )
    private String contactNumber;

    private WarehouseStatus status;
}