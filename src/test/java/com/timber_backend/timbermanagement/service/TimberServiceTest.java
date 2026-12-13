package com.timber_backend.timbermanagement.service;

import com.timber_backend.timbermanagement.dto.TimberResponseDTO;
import com.timber_backend.timbermanagement.exception.InsufficientStockException;
import com.timber_backend.timbermanagement.exception.TimberNotFoundException;
import com.timber_backend.timbermanagement.model.TimberItem;
import com.timber_backend.timbermanagement.model.TimberSummary;
import com.timber_backend.timbermanagement.repository.StockTransactionRepository;
import com.timber_backend.timbermanagement.repository.TimberRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TimberServiceTest {

    @Mock
    private TimberRepository timberRepository;

    @Mock
    private StockTransactionRepository transactionRepository;

    @InjectMocks
    private TimberService timberService;

    @Test
    void sellTimber_Success_DeductsStockAndReturnsUpdatedDTO() {
        // 1. Arrange (සූදානම් කිරීම)
        TimberItem teak = new TimberItem(1L, "Teak", 50.0, 12000.0);
        when(timberRepository.findById(1L)).thenReturn(Optional.of(teak));
        when(timberRepository.save(any(TimberItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // 2. Act (Method එක run කිරීම)
        TimberResponseDTO result = timberService.sellTimber(1L, 30.0);

        // 3. Assert (ප්‍රතිඵලය හරිද කියලා check කිරීම)
        assertEquals(20.0, result.getVolumeCubicFt());
        assertEquals(240000.0, result.getTotalValue());
        assertTrue(result.isLowStock()); // 20.0 <= 25.0 නිසා lowStock true වෙන්න ඕනේ
        verify(timberRepository, times(1)).save(teak);
    }

    @Test
    void sellTimber_InsufficientStock_ThrowsExceptionAndDoesNotSave() {
        // Arrange
        TimberItem mahogany = new TimberItem(2L, "Mahogany", 10.0, 9500.0);
        when(timberRepository.findById(2L)).thenReturn(Optional.of(mahogany));

        // Act & Assert (තියෙන stock එක 10.0, විකුණන්න හදන්නේ 25.0)
        assertThrows(InsufficientStockException.class, () -> timberService.sellTimber(2L, 25.0));

        // Error එකක් ආපු නිසා DB එකට save() call වෙන්න බැහැ
        verify(timberRepository, never()).save(any());
    }

    @Test
    void sellTimber_NotFound_ThrowsTimberNotFoundException() {
        // Arrange
        when(timberRepository.findById(99L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(TimberNotFoundException.class,
                () -> timberService.sellTimber(99L, 5.0));
    }


    


    @Test
    void getStockSummary_CalculatesTotalsAccurately() {
        // Arrange
        List<TimberItem> mockItems = List.of(
                new TimberItem(1L, "Teak", 10.0, 10000.0), // Value: 100,000
                new TimberItem(2L, "Mahogany", 20.0, 5000.0) // Value: 100,000
        );
        when(timberRepository.findAll()).thenReturn(mockItems);

        // Act
        TimberSummary summary = timberService.getStockSummary();

        // Assert
        assertEquals(2, summary.getTotalItems());
        assertEquals(30.0, summary.getTotalCubicFt());
        assertEquals(200000.0, summary.getTotalStockValue());
    }


    @Test
    void restockTimber_Success_AddsStockAndLogsTransaction() {
        // Arrange
        TimberItem teak = new TimberItem(1L, "Teak", 20.0, 12000.0);
        when(timberRepository.findById(1L)).thenReturn(Optional.of(teak));
        when(timberRepository.save(any(TimberItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        TimberResponseDTO result = timberService.restockTimber(1L, 30.0);

        // Assert
        assertEquals(50.0, result.getVolumeCubicFt());
        assertFalse(result.isLowStock()); // 50.0 > 25.0 නිසා lowStock false වෙන්න ඕනේ
        verify(timberRepository, times(1)).save(teak);
        verify(transactionRepository, times(1)).save(any());
    }
}