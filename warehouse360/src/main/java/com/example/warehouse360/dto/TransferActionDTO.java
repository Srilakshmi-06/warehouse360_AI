package com.example.warehouse360.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TransferActionDTO {

    @Size(max = 500)
    private String remarks;
}