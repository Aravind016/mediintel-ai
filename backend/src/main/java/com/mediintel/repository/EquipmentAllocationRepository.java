package com.mediintel.repository;

import com.mediintel.entity.EquipmentAllocation;
import com.mediintel.entity.EquipmentAllocationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EquipmentAllocationRepository extends JpaRepository<EquipmentAllocation, Long> {

    @EntityGraph(attributePaths = {"equipment", "patient", "patient.user", "department"})
    Optional<EquipmentAllocation> findByEquipmentIdAndStatus(Long equipmentId, EquipmentAllocationStatus status);

    @EntityGraph(attributePaths = {"equipment", "patient", "patient.user", "department"})
    List<EquipmentAllocation> findByEquipmentIdOrderByAllocatedAtDesc(Long equipmentId);

    boolean existsByEquipmentIdAndStatus(Long equipmentId, EquipmentAllocationStatus status);
}
