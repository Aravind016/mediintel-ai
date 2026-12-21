package com.mediintel.dto.billing;

import com.mediintel.entity.BillItemType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateBillItemRequest(
        @NotNull(message = "Item type is required")
        BillItemType itemType,

        @NotBlank(message = "Description is required")
        @Size(max = 255)
        String description,

        @NotNull(message = "Quantity is required")
        @Min(1)
        Integer quantity,

        @NotNull(message = "Unit price is required")
        @DecimalMin("0.0")
        BigDecimal unitPrice
) {
}
