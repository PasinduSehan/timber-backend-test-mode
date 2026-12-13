package com.timber_backend.timbermanagement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TimberRequestDTO {

    @NotBlank(message = "Wood type is required and cannot be empty")
    private String woodType;

    @Positive(message = "Volume (cubic ft) must be greater than 0")
    private double volumeCubicFt;

    @Positive(message = "Unit price must be greater than 0")
    private double unitPrice;
}