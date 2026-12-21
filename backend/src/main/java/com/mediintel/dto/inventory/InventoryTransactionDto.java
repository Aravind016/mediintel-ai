package com.mediintel.dto.inventory;

import com.mediintel.entity.InventoryTransaction;
import com.mediintel.entity.InventoryTransactionType;

import java.time.LocalDateTime;

public record InventoryTransactionDto(
        Long id,
        Long itemId,
        String sku,
        String itemName,
        InventoryTransactionType transactionType,
        Integer quantity,
        Integer previousQuantity,
        Integer newQuantity,
        String referenceNote,
        String performedByName,
        LocalDateTime transactionDate
) {
    public static InventoryTransactionDto from(InventoryTransaction tx) {
        return new InventoryTransactionDto(
                tx.getId(),
                tx.getItem().getId(),
                tx.getItem().getSku(),
                tx.getItem().getName(),
                tx.getTransactionType(),
                tx.getQuantity(),
                tx.getPreviousQuantity(),
                tx.getNewQuantity(),
                tx.getReferenceNote(),
                tx.getPerformedByUser() != null ? tx.getPerformedByUser().getFullName() : null,
                tx.getTransactionDate()
        );
    }
}
