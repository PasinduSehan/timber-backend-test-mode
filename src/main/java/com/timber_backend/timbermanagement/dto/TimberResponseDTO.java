package com.timber_backend.timbermanagement.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TimberResponseDTO {
    private Long id;
    private String woodType;
    private double volumeCubicFt;
    private double unitPrice;
    private double totalValue;
    private boolean lowStock;
}