package com.timber_backend.timbermanagement.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "timber_items")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TimberItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Wood type is required and cannot be empty")
    @Column(nullable = false)
    private String woodType;

    @Positive(message = "Volume (cubic ft) must be greater than 0")
    private double volumeCubicFt;

    @Positive(message = "Unit price must be greater than 0")
    private double unitPrice;
}