package com.mediintel.dto.inventory;

import com.mediintel.entity.InventoryCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateInventoryItemRequest(
        @NotBlank(message = "SKU is required")
        @Size(max = 40)
        String sku,

        @NotBlank(message = "Item name is required")
        @Size(max = 150)
        String name,

        @NotNull(message = "Category is required")
        InventoryCategory category,

        @NotNull(message = "Initial quantity is required")
        @Min(0)
        Integer quantityAvailable,

        @NotBlank(message = "Unit is required")
        @Size(max = 30)
        String unit,

        @NotNull(message = "Minimum stock level is required")
        @Min(0)
        Integer minStockLevel,

        @NotNull(message = "Unit price is required")
        @DecimalMin("0.0")
        BigDecimal unitPrice,

        @Size(max = 150)
        String supplierName,

        @Size(max = 100)
        String supplierContact,

        LocalDate expiryDate
) {
}
