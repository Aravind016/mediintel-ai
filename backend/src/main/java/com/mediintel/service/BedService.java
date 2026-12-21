package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.bed.*;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class BedService {

    private static final double SHORTAGE_THRESHOLD_PERCENT = 20.0;

    private final WardRepository wardRepository;
    private final BedRepository bedRepository;
    private final BedAllocationRepository bedAllocationRepository;
    private final AdmissionRepository admissionRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public BedService(
            WardRepository wardRepository,
            BedRepository bedRepository,
            BedAllocationRepository bedAllocationRepository,
            AdmissionRepository admissionRepository,
            DepartmentRepository departmentRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditService auditService
    ) {
        this.wardRepository = wardRepository;
        this.bedRepository = bedRepository;
        this.bedAllocationRepository = bedAllocationRepository;
        this.admissionRepository = admissionRepository;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<WardAvailabilityDto> getWardAvailability() {
        return wardRepository.findAllByOrderByIdAsc().stream()
                .map(this::toWardAvailability)
                .toList();
    }

    @Transactional
    public WardAvailabilityDto createWard(CreateWardRequest request, CustomUserDetails actor, String ipAddress) {
        String name = request.name().trim();
        if (wardRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Ward already exists with name: " + name);
        }
        Department dept = request.departmentId() != null
                ? departmentRepository.findById(request.departmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.departmentId()))
                : null;

        Ward ward = new Ward();
        ward.setDepartment(dept);
        ward.setName(name);
        ward.setWardType(request.wardType());
        ward.setFloorNumber(request.floorNumber() != null ? request.floorNumber() : 1);
        ward.setTotalCapacity(request.totalCapacity());
        ward.setDailyRate(request.dailyRate() != null ? request.dailyRate() : BigDecimal.ZERO);
        ward.setDescription(RequestUtils.trimToNull(request.description()));
        Ward saved = wardRepository.save(ward);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_WARD",
                "WARD",
                String.valueOf(saved.getId()),
                "Created ward " + saved.getName(),
                ipAddress
        );
        return toWardAvailability(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BedDto> listBeds(Long wardId, BedStatus status, Pageable pageable) {
        Page<BedDto> page = bedRepository.searchBeds(wardId, status, pageable).map(BedDto::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public BedDto createBed(CreateBedRequest request, CustomUserDetails actor, String ipAddress) {
        Ward ward = wardRepository.findById(request.wardId())
                .orElseThrow(() -> new ResourceNotFoundException("Ward not found with id: " + request.wardId()));
        String bedNumber = request.bedNumber().trim().toUpperCase();
        if (bedRepository.existsByWardIdAndBedNumberIgnoreCase(ward.getId(), bedNumber)) {
            throw new ConflictException("Bed " + bedNumber + " already exists in ward " + ward.getName());
        }

        Bed bed = new Bed();
        bed.setWard(ward);
        bed.setBedNumber(bedNumber);
        bed.setStatus(BedStatus.AVAILABLE);
        bed.setNotes(RequestUtils.trimToNull(request.notes()));
        Bed saved = bedRepository.save(bed);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_BED",
                "BED",
                String.valueOf(saved.getId()),
                "Registered bed " + saved.getBedNumber() + " in " + ward.getName(),
                ipAddress
        );
        return BedDto.from(saved);
    }

    @Transactional
    public BedDto updateBedStatus(Long bedId, UpdateBedStatusRequest request, CustomUserDetails actor, String ipAddress) {
        Bed bed = bedRepository.findByIdForUpdate(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found with id: " + bedId));

        if (bed.getStatus() == BedStatus.OCCUPIED && request.status() != BedStatus.OCCUPIED) {
            throw new ConflictException("Cannot change status of an occupied bed; release or discharge first");
        }
        if (request.status() == BedStatus.OCCUPIED) {
            throw new BadRequestException("Use bed allocation or patient admission to mark a bed OCCUPIED");
        }

        bed.setStatus(request.status());
        if (request.notes() != null) {
            bed.setNotes(RequestUtils.trimToNull(request.notes()));
        }
        Bed saved = bedRepository.save(bed);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_BED_STATUS",
                "BED",
                String.valueOf(saved.getId()),
                "Updated bed " + saved.getBedNumber() + " status to " + saved.getStatus(),
                ipAddress
        );
        return BedDto.from(saved);
    }

    @Transactional
    public BedAllocationDto allocateBed(AllocateBedRequest request, CustomUserDetails actor, String ipAddress) {
        Admission admission = admissionRepository.findWithDetailsById(request.admissionId())
                .orElseThrow(() -> new ResourceNotFoundException("Admission not found with id: " + request.admissionId()));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new BadRequestException("Beds can only be allocated to active ADMITTED records");
        }
        if (bedAllocationRepository.findByAdmissionIdAndStatus(admission.getId(), AllocationStatus.ACTIVE).isPresent()) {
            throw new ConflictException("Admission already has an active bed allocation");
        }

        Long targetWardId = request.preferredWardId() != null ? request.preferredWardId() : admission.getWard().getId();
        SeverityLevel priority = request.priorityLevel() != null ? request.priorityLevel() : admission.getSeverity();

        Bed bed = lockAndSelectAvailableBed(request.bedId(), targetWardId);
        BedAllocation allocation = assignBedToAdmissionInternal(
                bed,
                admission,
                priority,
                actor.getUserId(),
                RequestUtils.trimToNull(request.notes())
        );

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ALLOCATE_BED",
                "BED_ALLOCATION",
                String.valueOf(allocation.getId()),
                "Allocated bed " + bed.getBedNumber() + " to " + admission.getAdmissionCode(),
                ipAddress
        );
        return BedAllocationDto.from(allocation);
    }

    @Transactional
    public BedAllocationDto releaseBed(Long bedId, CustomUserDetails actor, String ipAddress) {
        Bed bed = bedRepository.findByIdForUpdate(bedId)
                .orElseThrow(() -> new ResourceNotFoundException("Bed not found with id: " + bedId));
        BedAllocation allocation = bedAllocationRepository.findByBedIdAndStatus(bed.getId(), AllocationStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("No active allocation found for bed " + bed.getBedNumber()));

        releaseAllocationInternal(allocation, bed);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "RELEASE_BED",
                "BED_ALLOCATION",
                String.valueOf(allocation.getId()),
                "Released bed " + bed.getBedNumber(),
                ipAddress
        );
        return BedAllocationDto.from(allocation);
    }

    @Transactional
    public Bed lockAndSelectAvailableBed(Long requestedBedId, Long wardId) {
        if (requestedBedId != null) {
            Bed bed = bedRepository.findByIdForUpdate(requestedBedId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bed not found with id: " + requestedBedId));
            if (bed.getStatus() != BedStatus.AVAILABLE) {
                throw new ConflictException("Bed " + bed.getBedNumber() + " is not available (status=" + bed.getStatus() + ")");
            }
            if (bedAllocationRepository.existsByBedIdAndStatus(bed.getId(), AllocationStatus.ACTIVE)) {
                throw new ConflictException("Bed " + bed.getBedNumber() + " already has an active allocation");
            }
            return bed;
        }

        List<Bed> availableBeds = bedRepository.findByWardIdAndStatusForUpdate(wardId, BedStatus.AVAILABLE);
        if (availableBeds.isEmpty()) {
            throw new ConflictException("No available beds in requested ward (id=" + wardId + ")");
        }
        return availableBeds.get(0);
    }

    @Transactional
    public BedAllocation assignBedToAdmissionInternal(
            Bed lockedBed,
            Admission admission,
            SeverityLevel priority,
            Long actorUserId,
            String notes
    ) {
        lockedBed.setStatus(BedStatus.OCCUPIED);
        bedRepository.save(lockedBed);

        admission.setBed(lockedBed);
        admission.setWard(lockedBed.getWard());
        admissionRepository.save(admission);

        User allocator = actorUserId != null ? userRepository.findById(actorUserId).orElse(null) : null;

        BedAllocation allocation = new BedAllocation();
        allocation.setBed(lockedBed);
        allocation.setPatient(admission.getPatient());
        allocation.setAdmission(admission);
        allocation.setAllocatedByUser(allocator);
        allocation.setAllocatedAt(LocalDateTime.now());
        allocation.setPriorityLevel(priority);
        allocation.setStatus(AllocationStatus.ACTIVE);
        allocation.setActiveLockFlag((byte) 1);
        allocation.setNotes(notes);
        BedAllocation saved = bedAllocationRepository.save(allocation);
        triggerShortageAlertIfNeeded(lockedBed.getWard());
        return saved;
    }

    private void triggerShortageAlertIfNeeded(Ward ward) {
        WardAvailabilityDto avail = toWardAvailability(ward);
        if (avail.shortageAlert()) {
            LocalDate today = LocalDate.now();
            String title = "Bed Shortage Alert: " + ward.getName();
            String msg = ward.getName() + " has only " + avail.availableBeds() + " of " + avail.totalBeds()
                    + " beds available (" + avail.occupancyPercent() + "% occupied).";
            notificationService.createAlertIfNotDuplicate(null, "STAFF", title, msg, "BED_SHORTAGE", "BED_SHORTAGE_STAFF:" + ward.getId() + ":" + today);
            notificationService.createAlertIfNotDuplicate(null, "ADMIN", title, msg, "BED_SHORTAGE", "BED_SHORTAGE_ADMIN:" + ward.getId() + ":" + today);
        }
    }

    @Transactional
    public void releaseAllocationInternal(BedAllocation allocation, Bed lockedBed) {
        allocation.setStatus(AllocationStatus.RELEASED);
        allocation.setActiveLockFlag(null);
        allocation.setReleasedAt(LocalDateTime.now());
        bedAllocationRepository.save(allocation);

        lockedBed.setStatus(BedStatus.AVAILABLE);
        bedRepository.save(lockedBed);
    }

    private WardAvailabilityDto toWardAvailability(Ward ward) {
        long total = bedRepository.countByWardId(ward.getId());
        long available = bedRepository.countByWardIdAndStatus(ward.getId(), BedStatus.AVAILABLE);
        long occupied = bedRepository.countByWardIdAndStatus(ward.getId(), BedStatus.OCCUPIED);
        long maintenance = bedRepository.countByWardIdAndStatus(ward.getId(), BedStatus.MAINTENANCE);
        double occupancyPct = total == 0 ? 0.0 : Math.round(((double) occupied / total) * 1000.0) / 10.0;
        double availablePct = total == 0 ? 0.0 : ((double) available / total) * 100.0;
        boolean shortageAlert = total > 0 && availablePct <= SHORTAGE_THRESHOLD_PERCENT;

        return new WardAvailabilityDto(
                ward.getId(),
                ward.getName(),
                ward.getWardType(),
                ward.getFloorNumber(),
                ward.getTotalCapacity(),
                ward.getDailyRate(),
                total,
                available,
                occupied,
                maintenance,
                occupancyPct,
                shortageAlert
        );
    }
}
