package com.mediintel.repository;

import com.mediintel.entity.InventoryCategory;
import com.mediintel.entity.InventoryItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, Long> {

    boolean existsBySkuIgnoreCase(String sku);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventoryItem i WHERE i.id = :id")
    Optional<InventoryItem> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT i FROM InventoryItem i WHERE i.quantityAvailable <= i.minStockLevel ORDER BY i.quantityAvailable ASC")
    List<InventoryItem> findLowStockItems();

    @Query("""
            SELECT i FROM InventoryItem i
            WHERE (:category IS NULL OR i.category = :category)
              AND (:lowStockOnly = false OR i.quantityAvailable <= i.minStockLevel)
              AND (:search IS NULL OR LOWER(i.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(i.sku) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<InventoryItem> searchItems(
            @Param("category") InventoryCategory category,
            @Param("lowStockOnly") boolean lowStockOnly,
            @Param("search") String search,
            Pageable pageable
    );
}
