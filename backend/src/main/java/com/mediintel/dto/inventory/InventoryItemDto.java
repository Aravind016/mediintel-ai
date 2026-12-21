package com.mediintel.dto.inventory;

import com.mediintel.entity.InventoryCategory;
import com.mediintel.entity.InventoryItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record InventoryItemDto(
        Long id,
        String sku,
        String name,
        InventoryCategory category,
        Integer quantityAvailable,
        String unit,
        Integer minStockLevel,
        boolean lowStock,
        BigDecimal unitPrice,
        String supplierName,
        String supplierContact,
        LocalDate expiryDate,
        LocalDateTime lastRestockedAt
) {
    public static InventoryItemDto from(InventoryItem item) {
        return new InventoryItemDto(
                item.getId(),
                item.getSku(),
                item.getName(),
                item.getCategory(),
                item.getQuantityAvailable(),
                item.getUnit(),
                item.getMinStockLevel(),
                item.getQuantityAvailable() <= item.getMinStockLevel(),
                item.getUnitPrice(),
                item.getSupplierName(),
                item.getSupplierContact(),
                item.getExpiryDate(),
                item.getLastRestockedAt()
        );
    }
}
