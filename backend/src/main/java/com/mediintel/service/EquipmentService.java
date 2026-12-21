package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.equipment.*;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.*;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final EquipmentAllocationRepository allocationRepository;
    private final DepartmentRepository departmentRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public EquipmentService(
            EquipmentRepository equipmentRepository,
            EquipmentAllocationRepository allocationRepository,
            DepartmentRepository departmentRepository,
            PatientRepository patientRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.equipmentRepository = equipmentRepository;
        this.allocationRepository = allocationRepository;
        this.departmentRepository = departmentRepository;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PagedResponse<EquipmentDto> listEquipment(Long departmentId, EquipmentStatus status, String search, Pageable pageable) {
        Page<EquipmentDto> page = equipmentRepository
                .searchEquipment(departmentId, status, RequestUtils.trimToNull(search), pageable)
                .map(EquipmentDto::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public EquipmentDto registerEquipment(CreateEquipmentRequest request, CustomUserDetails actor, String ipAddress) {
        String assetCode = request.assetCode().trim().toUpperCase();
        if (equipmentRepository.existsByAssetCodeIgnoreCase(assetCode)) {
            throw new ConflictException("Equipment already exists with asset code: " + assetCode);
        }
        Department dept = request.departmentId() != null
                ? departmentRepository.findById(request.departmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.departmentId()))
                : null;

        Equipment equip = new Equipment();
        equip.setAssetCode(assetCode);
        equip.setName(request.name().trim());
        equip.setCategory(request.category().trim());
        equip.setDepartment(dept);
        equip.setSerialNumber(RequestUtils.trimToNull(request.serialNumber()));
        equip.setStatus(EquipmentStatus.AVAILABLE);
        equip.setPurchaseDate(request.purchaseDate());
        equip.setLastMaintenanceDate(request.lastMaintenanceDate());
        equip.setNextMaintenanceDate(request.nextMaintenanceDate());
        equip.setNotes(RequestUtils.trimToNull(request.notes()));
        Equipment saved = equipmentRepository.save(equip);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "REGISTER_EQUIPMENT",
                "EQUIPMENT",
                String.valueOf(saved.getId()),
                "Registered equipment " + saved.getAssetCode() + " (" + saved.getName() + ")",
                ipAddress
        );
        return EquipmentDto.from(saved);
    }

    @Transactional
    public EquipmentDto updateStatus(Long id, UpdateEquipmentStatusRequest request, CustomUserDetails actor, String ipAddress) {
        Equipment equip = equipmentRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id: " + id));
        if (equip.getStatus() == EquipmentStatus.IN_USE && request.status() != EquipmentStatus.IN_USE) {
            throw new ConflictException("Cannot change status while equipment is IN_USE; return it first");
        }
        if (request.status() == EquipmentStatus.IN_USE) {
            throw new BadRequestException("Use /allocate endpoint to mark equipment IN_USE");
        }

        equip.setStatus(request.status());
        if (request.lastMaintenanceDate() != null) {
            equip.setLastMaintenanceDate(request.lastMaintenanceDate());
        }
        if (request.nextMaintenanceDate() != null) {
            equip.setNextMaintenanceDate(request.nextMaintenanceDate());
        }
        if (request.notes() != null) {
            equip.setNotes(RequestUtils.trimToNull(request.notes()));
        }
        Equipment saved = equipmentRepository.save(equip);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_EQUIPMENT_STATUS",
                "EQUIPMENT",
                String.valueOf(saved.getId()),
                "Updated " + saved.getAssetCode() + " status to " + saved.getStatus(),
                ipAddress
        );
        return EquipmentDto.from(saved);
    }

    @Transactional
    public EquipmentAllocationDto allocateEquipment(Long equipmentId, AllocateEquipmentRequest request, CustomUserDetails actor, String ipAddress) {
        Equipment equip = equipmentRepository.findByIdForUpdate(equipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id: " + equipmentId));

        if (equip.getStatus() != EquipmentStatus.AVAILABLE) {
            throw new ConflictException("Equipment " + equip.getAssetCode() + " is not available (status=" + equip.getStatus() + ")");
        }
        if (allocationRepository.existsByEquipmentIdAndStatus(equip.getId(), EquipmentAllocationStatus.ACTIVE)) {
            throw new ConflictException("Equipment " + equip.getAssetCode() + " already has an active allocation");
        }

        Patient patient = request != null && request.patientId() != null
                ? patientRepository.findWithUserById(request.patientId())
                        .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + request.patientId()))
                : null;
        Department dept = request != null && request.departmentId() != null
                ? departmentRepository.findById(request.departmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.departmentId()))
                : equip.getDepartment();
        User allocator = userRepository.findById(actor.getUserId()).orElse(null);

        equip.setStatus(EquipmentStatus.IN_USE);
        equipmentRepository.save(equip);

        EquipmentAllocation allocation = new EquipmentAllocation();
        allocation.setEquipment(equip);
        allocation.setPatient(patient);
        allocation.setDepartment(dept);
        allocation.setAllocatedByUser(allocator);
        allocation.setAllocatedAt(LocalDateTime.now());
        allocation.setExpectedReturnAt(request != null ? request.expectedReturnAt() : null);
        allocation.setStatus(EquipmentAllocationStatus.ACTIVE);
        allocation.setActiveLockFlag((byte) 1);
        allocation.setPurpose(request != null ? RequestUtils.trimToNull(request.purpose()) : null);
        EquipmentAllocation saved = allocationRepository.save(allocation);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ALLOCATE_EQUIPMENT",
                "EQUIPMENT_ALLOCATION",
                String.valueOf(saved.getId()),
                "Allocated equipment " + equip.getAssetCode(),
                ipAddress
        );
        return EquipmentAllocationDto.from(saved);
    }

    @Transactional
    public EquipmentAllocationDto returnEquipment(Long equipmentId, CustomUserDetails actor, String ipAddress) {
        Equipment equip = equipmentRepository.findByIdForUpdate(equipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Equipment not found with id: " + equipmentId));
        EquipmentAllocation active = allocationRepository.findByEquipmentIdAndStatus(equip.getId(), EquipmentAllocationStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("No active allocation found for equipment " + equip.getAssetCode()));

        active.setStatus(EquipmentAllocationStatus.RETURNED);
        active.setActiveLockFlag(null);
        active.setReturnedAt(LocalDateTime.now());
        EquipmentAllocation saved = allocationRepository.save(active);

        equip.setStatus(EquipmentStatus.AVAILABLE);
        equipmentRepository.save(equip);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "RETURN_EQUIPMENT",
                "EQUIPMENT_ALLOCATION",
                String.valueOf(saved.getId()),
                "Returned equipment " + equip.getAssetCode(),
                ipAddress
        );
        return EquipmentAllocationDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<EquipmentAllocationDto> getAllocationHistory(Long equipmentId) {
        if (!equipmentRepository.existsById(equipmentId)) {
            throw new ResourceNotFoundException("Equipment not found with id: " + equipmentId);
        }
        return allocationRepository.findByEquipmentIdOrderByAllocatedAtDesc(equipmentId)
                .stream()
                .map(EquipmentAllocationDto::from)
                .toList();
    }
}
