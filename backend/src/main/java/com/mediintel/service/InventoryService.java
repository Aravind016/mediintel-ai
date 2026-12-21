package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.inventory.*;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.InventoryItemRepository;
import com.mediintel.repository.InventoryTransactionRepository;
import com.mediintel.repository.UserRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class InventoryService {

    private final InventoryItemRepository itemRepository;
    private final InventoryTransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public InventoryService(
            InventoryItemRepository itemRepository,
            InventoryTransactionRepository transactionRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditService auditService
    ) {
        this.itemRepository = itemRepository;
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<InventoryItemDto> listItems(
            InventoryCategory category,
            boolean lowStockOnly,
            String search,
            Pageable pageable
    ) {
        Page<InventoryItemDto> page = itemRepository
                .searchItems(category, lowStockOnly, RequestUtils.trimToNull(search), pageable)
                .map(InventoryItemDto::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public List<InventoryItemDto> listLowStockItems() {
        return itemRepository.findLowStockItems().stream()
                .map(InventoryItemDto::from)
                .toList();
    }

    @Transactional
    public InventoryItemDto createItem(CreateInventoryItemRequest request, CustomUserDetails actor, String ipAddress) {
        String sku = request.sku().trim().toUpperCase();
        if (itemRepository.existsBySkuIgnoreCase(sku)) {
            throw new ConflictException("Inventory item already exists with SKU: " + sku);
        }

        InventoryItem item = new InventoryItem();
        item.setSku(sku);
        item.setName(request.name().trim());
        item.setCategory(request.category());
        item.setQuantityAvailable(request.quantityAvailable());
        item.setUnit(request.unit().trim().toUpperCase());
        item.setMinStockLevel(request.minStockLevel());
        item.setUnitPrice(request.unitPrice());
        item.setSupplierName(RequestUtils.trimToNull(request.supplierName()));
        item.setSupplierContact(RequestUtils.trimToNull(request.supplierContact()));
        item.setExpiryDate(request.expiryDate());
        if (request.quantityAvailable() > 0) {
            item.setLastRestockedAt(LocalDateTime.now());
        }

        InventoryItem saved = itemRepository.save(item);
        if (saved.getQuantityAvailable() > 0) {
            User actorUser = userRepository.findById(actor.getUserId()).orElse(null);
            InventoryTransaction tx = new InventoryTransaction();
            tx.setItem(saved);
            tx.setTransactionType(InventoryTransactionType.STOCK_IN);
            tx.setQuantity(saved.getQuantityAvailable());
            tx.setPreviousQuantity(0);
            tx.setNewQuantity(saved.getQuantityAvailable());
            tx.setReferenceNote("Initial inventory creation");
            tx.setPerformedByUser(actorUser);
            tx.setTransactionDate(LocalDateTime.now());
            transactionRepository.save(tx);
        }

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_INVENTORY_ITEM",
                "INVENTORY_ITEM",
                String.valueOf(saved.getId()),
                "Added SKU " + saved.getSku() + " (" + saved.getName() + ")",
                ipAddress
        );
        return InventoryItemDto.from(saved);
    }

    @Transactional
    public InventoryTransactionDto recordTransaction(
            Long itemId,
            StockAdjustmentRequest request,
            CustomUserDetails actor,
            String ipAddress
    ) {
        InventoryItem item = itemRepository.findByIdForUpdate(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found with id: " + itemId));

        int prev = item.getQuantityAvailable();
        int delta = request.quantity();
        int updatedQty;

        switch (request.transactionType()) {
            case STOCK_IN -> {
                updatedQty = prev + delta;
                item.setLastRestockedAt(LocalDateTime.now());
            }
            case STOCK_OUT, EXPIRED -> {
                if (prev < delta) {
                    throw new BadRequestException("Insufficient stock for " + item.getName()
                            + " (available=" + prev + ", requested=" + delta + ")");
                }
                updatedQty = prev - delta;
            }
            case ADJUSTMENT -> updatedQty = delta;
            default -> throw new BadRequestException("Unsupported transaction type");
        }

        item.setQuantityAvailable(updatedQty);
        itemRepository.save(item);

        if (updatedQty <= item.getMinStockLevel()) {
            LocalDate today = LocalDate.now();
            String title = "Low Inventory Alert: " + item.getName();
            String msg = item.getName() + " (" + item.getSku() + ") dropped to "
                    + updatedQty + " " + item.getUnit()
                    + " (minimum threshold: " + item.getMinStockLevel() + ").";
            notificationService.createAlertIfNotDuplicate(null, "STAFF", title, msg, "LOW_INVENTORY", "LOW_STOCK_STAFF:" + item.getId() + ":" + today);
            notificationService.createAlertIfNotDuplicate(null, "ADMIN", title, msg, "LOW_INVENTORY", "LOW_STOCK_ADMIN:" + item.getId() + ":" + today);
        }

        User actorUser = userRepository.findById(actor.getUserId()).orElse(null);
        InventoryTransaction tx = new InventoryTransaction();
        tx.setItem(item);
        tx.setTransactionType(request.transactionType());
        tx.setQuantity(delta);
        tx.setPreviousQuantity(prev);
        tx.setNewQuantity(updatedQty);
        tx.setReferenceNote(RequestUtils.trimToNull(request.referenceNote()));
        tx.setPerformedByUser(actorUser);
        tx.setTransactionDate(LocalDateTime.now());
        InventoryTransaction savedTx = transactionRepository.save(tx);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "INVENTORY_" + request.transactionType().name(),
                "INVENTORY_ITEM",
                String.valueOf(item.getId()),
                item.getSku() + " qty " + prev + " -> " + updatedQty,
                ipAddress
        );
        return InventoryTransactionDto.from(savedTx);
    }

    @Transactional(readOnly = true)
    public PagedResponse<InventoryTransactionDto> getTransactions(Long itemId, Pageable pageable) {
        if (!itemRepository.existsById(itemId)) {
            throw new ResourceNotFoundException("Inventory item not found with id: " + itemId);
        }
        Page<InventoryTransactionDto> page = transactionRepository
                .findByItemIdOrderByTransactionDateDesc(itemId, pageable)
                .map(InventoryTransactionDto::from);
        return PagedResponse.from(page);
    }
}
