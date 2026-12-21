package com.mediintel.repository;

import com.mediintel.entity.AllocationStatus;
import com.mediintel.entity.BedAllocation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BedAllocationRepository extends JpaRepository<BedAllocation, Long> {

    @EntityGraph(attributePaths = {"bed", "bed.ward", "patient", "patient.user", "admission"})
    Optional<BedAllocation> findByBedIdAndStatus(Long bedId, AllocationStatus status);

    @EntityGraph(attributePaths = {"bed", "bed.ward", "patient", "patient.user", "admission"})
    Optional<BedAllocation> findByAdmissionIdAndStatus(Long admissionId, AllocationStatus status);

    boolean existsByBedIdAndStatus(Long bedId, AllocationStatus status);
}
