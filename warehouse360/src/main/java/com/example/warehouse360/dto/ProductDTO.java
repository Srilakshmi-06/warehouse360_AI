package com.example.warehouse360.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

import com.example.warehouse360.enums.ProductCategory;
import com.example.warehouse360.enums.ProductStatus;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductDTO {

    @NotBlank(message = "SKU is required")
    private String sku;

    @NotBlank(message = "Product name is required")
    private String name;

    @Size(max = 1000, message = "Description is too long")
    private String description;

    @NotNull(message = "Category is required")
    private ProductCategory category;

    @NotNull(message = "Unit price is required")
    @PositiveOrZero(message = "Price cannot be negative")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal unitPrice;

    @NotBlank(message = "Unit of measure is required")
    private String unitOfMeasure;

    private ProductStatus status;
}