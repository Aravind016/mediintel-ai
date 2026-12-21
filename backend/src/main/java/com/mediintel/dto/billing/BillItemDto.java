package com.mediintel.dto.billing;

import com.mediintel.entity.BillItem;
import com.mediintel.entity.BillItemType;

import java.math.BigDecimal;

public record BillItemDto(
        Long id,
        BillItemType itemType,
        String description,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal
) {
    public static BillItemDto from(BillItem item) {
        return new BillItemDto(
                item.getId(),
                item.getItemType(),
                item.getDescription(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineTotal()
        );
    }
}
