package com.timber_backend.timbermanagement.controller;

import com.timber_backend.timbermanagement.model.StockTransaction;
import com.timber_backend.timbermanagement.dto.TimberRequestDTO;
import com.timber_backend.timbermanagement.dto.TimberResponseDTO;
import com.timber_backend.timbermanagement.model.TimberSummary;
import com.timber_backend.timbermanagement.service.TimberService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/timber")
@CrossOrigin(origins = "*")
public class TimberController {

    private final TimberService timberService;

    public TimberController(TimberService timberService) {
        this.timberService = timberService;
    }

    @GetMapping
    public Page<TimberResponseDTO> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "asc") String direction
    ) {
        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        Pageable pageable = PageRequest.of(page, size, sort);
        return timberService.getAllTimber(pageable);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TimberResponseDTO> getById(@PathVariable Long id) {
        return timberService.getTimberById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/search")
    public List<TimberResponseDTO> search(@RequestParam String woodType) {
        return timberService.searchByWoodType(woodType);
    }

    @GetMapping("/summary")
    public TimberSummary getSummary() {
        return timberService.getStockSummary();
    }

    @PostMapping
    public TimberResponseDTO create(@Valid @RequestBody TimberRequestDTO requestDTO) {
        return timberService.addTimber(requestDTO);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TimberResponseDTO> update(@PathVariable Long id, @Valid @RequestBody TimberRequestDTO requestDTO) {
        return timberService.updateTimber(id, requestDTO)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> delete(@PathVariable Long id) {
        boolean removed = timberService.deleteTimber(id);
        if (removed) {
            return ResponseEntity.ok("Timber item deleted successfully");
        }
        return ResponseEntity.notFound().build();
    }

    @PatchMapping("/{id}/sell")
    public TimberResponseDTO sellStock(@PathVariable Long id, @RequestParam double qty) {
        return timberService.sellTimber(id, qty);
    }

    @GetMapping("/low-stock")
    public List<TimberResponseDTO> getLowStock(@RequestParam(defaultValue = "25.0") double threshold) {
        return timberService.getLowStockItems(threshold);
    }

    // 10. මුළු Stock Transaction History එක pagination එක්ක බලන්න (අලුත්ම ඒවා මුලින්ම)
    @GetMapping("/transactions")
    public Page<StockTransaction> getTransactionHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return timberService.getTransactionHistory(pageable);
    }

    // 11. විශේෂිත Timber Item ID එකකට අදාළ Transaction History එක බලන්න
    @GetMapping("/{id}/transactions")
    public List<StockTransaction> getItemTransactionHistory(@PathVariable Long id) {
        return timberService.getTransactionsByTimberId(id);
    }

    // 12. දැනට තියෙන ලී තොගයකට අලුත් stock එකක් එකතු කරන්න (Restock)
    @PatchMapping("/{id}/restock")
    public TimberResponseDTO restock(@PathVariable Long id, @RequestParam double qty) {
        return timberService.restockTimber(id, qty);
    }
}