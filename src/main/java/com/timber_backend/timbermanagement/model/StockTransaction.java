package com.timber_backend.timbermanagement.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "stock_transactions")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class StockTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long timberItemId;

    @Column(nullable = false)
    private String woodType;

    @Column(nullable = false)
    private String transactionType; // "STOCK_IN" (Add) හෝ "STOCK_OUT" (Sell)

    @Column(nullable = false)
    private double quantityCubicFt;

    @Column(nullable = false)
    private double unitPrice;

    @Column(nullable = false)
    private double totalAmount;

    @Column(nullable = false)
    private double remainingStockCubicFt;

    @Column(nullable = false)
    private String performedBy; // Login වෙලා හිටපු user ගේ username එක

    @Column(nullable = false)
    private LocalDateTime timestamp;
}