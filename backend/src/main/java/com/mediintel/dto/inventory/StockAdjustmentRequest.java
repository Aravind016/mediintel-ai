package com.mediintel.dto.inventory;

import com.mediintel.entity.InventoryTransactionType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StockAdjustmentRequest(
        @NotNull(message = "Transaction type is required")
        InventoryTransactionType transactionType,

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be positive")
        Integer quantity,

        @Size(max = 300)
        String referenceNote
) {
}
