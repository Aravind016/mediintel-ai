package com.mediintel.repository;

import com.mediintel.entity.InventoryTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryTransactionRepository extends JpaRepository<InventoryTransaction, Long> {

    @EntityGraph(attributePaths = {"item", "performedByUser"})
    Page<InventoryTransaction> findByItemIdOrderByTransactionDateDesc(Long itemId, Pageable pageable);
}
