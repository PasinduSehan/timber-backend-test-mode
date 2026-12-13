package com.timber_backend.timbermanagement.repository;

import com.timber_backend.timbermanagement.model.StockTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StockTransactionRepository extends JpaRepository<StockTransaction, Long> {

    Page<StockTransaction> findAllByOrderByTimestampDesc(Pageable pageable);

    List<StockTransaction> findByTimberItemIdOrderByTimestampDesc(Long timberItemId);

    // STOCK_IN හෝ STOCK_OUT මුළු මුදල ගණනය කරන්න
    @Query("SELECT COALESCE(SUM(t.totalAmount), 0.0) FROM StockTransaction t WHERE t.transactionType = :type")
    double sumTotalAmountByTransactionType(@Param("type") String type);
}