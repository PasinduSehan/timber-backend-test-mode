package com.timber_backend.timbermanagement.service;

import com.timber_backend.timbermanagement.dto.TimberRequestDTO;
import com.timber_backend.timbermanagement.dto.TimberResponseDTO;
import com.timber_backend.timbermanagement.exception.InsufficientStockException;
import com.timber_backend.timbermanagement.exception.TimberNotFoundException;
import com.timber_backend.timbermanagement.model.StockTransaction;
import com.timber_backend.timbermanagement.model.TimberItem;
import com.timber_backend.timbermanagement.model.TimberSummary;
import com.timber_backend.timbermanagement.repository.StockTransactionRepository;
import com.timber_backend.timbermanagement.repository.TimberRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class TimberService {

    private static final double DEFAULT_LOW_STOCK_THRESHOLD = 25.0;
    private final TimberRepository timberRepository;
    private final StockTransactionRepository transactionRepository;

    public TimberService(TimberRepository timberRepository,
                         StockTransactionRepository transactionRepository) {
        this.timberRepository = timberRepository;
        this.transactionRepository = transactionRepository;
    }

    @PostConstruct
    public void seedInitialData() {
        if (timberRepository.count() == 0) {
            timberRepository.saveAll(List.of(
                    new TimberItem(null, "Teak", 45.5, 12000.0),
                    new TimberItem(null, "Mahogany", 30.0, 9500.0),
                    new TimberItem(null, "Jak", 20.0, 11000.0)
            ));
        }
    }

    // දැනට JWT token එකෙන් login වෙලා ඉන්න user ගේ username එක ගන්න helper method එක
    private String getCurrentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            return auth.getName();
        }
        return "SYSTEM";
    }

    private void recordTransaction(TimberItem item, String type, double quantity) {
        StockTransaction tx = new StockTransaction(
                null,
                item.getId(),
                item.getWoodType(),
                type,
                quantity,
                item.getUnitPrice(),
                quantity * item.getUnitPrice(),
                item.getVolumeCubicFt(),
                getCurrentUsername(),
                LocalDateTime.now()
        );
        transactionRepository.save(tx);
    }

    private TimberResponseDTO mapToResponseDTO(TimberItem item) {
        double totalValue = item.getVolumeCubicFt() * item.getUnitPrice();
        boolean isLowStock = item.getVolumeCubicFt() <= DEFAULT_LOW_STOCK_THRESHOLD;

        return new TimberResponseDTO(
                item.getId(),
                item.getWoodType(),
                item.getVolumeCubicFt(),
                item.getUnitPrice(),
                totalValue,
                isLowStock
        );
    }

    public Page<TimberResponseDTO> getAllTimber(Pageable pageable) {
        return timberRepository.findAll(pageable).map(this::mapToResponseDTO);
    }

    public Optional<TimberResponseDTO> getTimberById(Long id) {
        return timberRepository.findById(id).map(this::mapToResponseDTO);
    }

    public List<TimberResponseDTO> searchByWoodType(String woodType) {
        return timberRepository.findByWoodTypeContainingIgnoreCase(woodType)
                .stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    @Transactional
    public TimberResponseDTO addTimber(TimberRequestDTO requestDTO) {
        TimberItem entity = new TimberItem();
        entity.setWoodType(requestDTO.getWoodType());
        entity.setVolumeCubicFt(requestDTO.getVolumeCubicFt());
        entity.setUnitPrice(requestDTO.getUnitPrice());

        TimberItem saved = timberRepository.save(entity);

        // STOCK_IN transaction එක log කරන්න
        recordTransaction(saved, "STOCK_IN", saved.getVolumeCubicFt());

        return mapToResponseDTO(saved);
    }

    public Optional<TimberResponseDTO> updateTimber(Long id, TimberRequestDTO requestDTO) {
        return timberRepository.findById(id).map(existing -> {
            existing.setWoodType(requestDTO.getWoodType());
            existing.setVolumeCubicFt(requestDTO.getVolumeCubicFt());
            existing.setUnitPrice(requestDTO.getUnitPrice());
            TimberItem updated = timberRepository.save(existing);
            return mapToResponseDTO(updated);
        });
    }

    public boolean deleteTimber(Long id) {
        if (timberRepository.existsById(id)) {
            timberRepository.deleteById(id);
            return true;
        }
        return false;
    }

    public TimberSummary getStockSummary() {
        List<TimberItem> allItems = timberRepository.findAll();
        int totalItems = allItems.size();

        double totalCubicFt = allItems.stream()
                .mapToDouble(TimberItem::getVolumeCubicFt)
                .sum();

        double totalStockValue = allItems.stream()
                .mapToDouble(item -> item.getVolumeCubicFt() * item.getUnitPrice())
                .sum();

        long lowStockCount = allItems.stream()
                .filter(item -> item.getVolumeCubicFt() <= DEFAULT_LOW_STOCK_THRESHOLD)
                .count();

        double totalStockInAmount = transactionRepository.sumTotalAmountByTransactionType("STOCK_IN");
        double totalStockOutAmount = transactionRepository.sumTotalAmountByTransactionType("STOCK_OUT");

        return new TimberSummary(
                totalItems,
                totalCubicFt,
                totalStockValue,
                lowStockCount,
                totalStockInAmount,
                totalStockOutAmount
        );
    }

    @Transactional
    public TimberResponseDTO sellTimber(Long id, double quantityToSell) {
        if (quantityToSell <= 0) {
            throw new IllegalArgumentException("Quantity to sell must be greater than 0");
        }

        TimberItem item = timberRepository.findById(id)
                .orElseThrow(() -> new TimberNotFoundException("Timber item not found with ID: " + id));

        if (item.getVolumeCubicFt() < quantityToSell) {
            throw new InsufficientStockException(
                    "Insufficient stock for " + item.getWoodType() +
                    ". Available: " + item.getVolumeCubicFt() + " cu.ft, Requested: " + quantityToSell + " cu.ft"
            );
        }

        item.setVolumeCubicFt(item.getVolumeCubicFt() - quantityToSell);
        TimberItem saved = timberRepository.save(item);

        // STOCK_OUT transaction එක log කරන්න
        recordTransaction(saved, "STOCK_OUT", quantityToSell);

        return mapToResponseDTO(saved);
    }


@Transactional
    public TimberResponseDTO restockTimber(Long id, double quantityToAdd) {
        if (quantityToAdd <= 0) {
            throw new IllegalArgumentException("Quantity to restock must be greater than 0");
        }

        TimberItem item = timberRepository.findById(id)
                .orElseThrow(() -> new TimberNotFoundException("Timber item not found with ID: " + id));

        item.setVolumeCubicFt(item.getVolumeCubicFt() + quantityToAdd);
        TimberItem saved = timberRepository.save(item);

        // STOCK_IN transaction එක log කරන්න
        recordTransaction(saved, "STOCK_IN", quantityToAdd);

        return mapToResponseDTO(saved);
    }



    public List<TimberResponseDTO> getLowStockItems(double threshold) {
        return timberRepository.findByVolumeCubicFtLessThanEqual(threshold)
                .stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    // Transaction History API සඳහා methods 2
    public Page<StockTransaction> getTransactionHistory(Pageable pageable) {
        return transactionRepository.findAllByOrderByTimestampDesc(pageable);
    }

    public List<StockTransaction> getTransactionsByTimberId(Long timberId) {
        return transactionRepository.findByTimberItemIdOrderByTimestampDesc(timberId);
    }
}

