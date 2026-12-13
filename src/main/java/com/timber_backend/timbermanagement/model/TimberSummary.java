package com.timber_backend.timbermanagement.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TimberSummary {
    private int totalItems;
    private double totalCubicFt;
    private double totalStockValue;
    private long lowStockCount;
    private double totalStockInAmount;
    private double totalStockOutAmount;
}

