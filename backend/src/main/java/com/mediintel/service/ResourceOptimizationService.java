package com.mediintel.service;

import com.mediintel.dto.bed.AllocateBedRequest;
import com.mediintel.dto.bed.WardAvailabilityDto;
import com.mediintel.dto.equipment.AllocateEquipmentRequest;
import com.mediintel.dto.resource.AllocateResourceRequest;
import com.mediintel.dto.resource.BedRecommendationDto;
import com.mediintel.dto.resource.DoctorRecommendationDto;
import com.mediintel.dto.schedule.DoctorSlotsResponse;
import com.mediintel.dto.schedule.TimeSlotDto;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ConflictException;
import com.mediintel.repository.AppointmentRepository;
import com.mediintel.repository.DoctorRepository;
import com.mediintel.security.CustomUserDetails;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ResourceOptimizationService {

    private final BedService bedService;
    private final EquipmentService equipmentService;
    private final DoctorRepository doctorRepository;
    private final DoctorScheduleService doctorScheduleService;
    private final AppointmentRepository appointmentRepository;

    public ResourceOptimizationService(
            BedService bedService,
            EquipmentService equipmentService,
            DoctorRepository doctorRepository,
            DoctorScheduleService doctorScheduleService,
            AppointmentRepository appointmentRepository
    ) {
        this.bedService = bedService;
        this.equipmentService = equipmentService;
        this.doctorRepository = doctorRepository;
        this.doctorScheduleService = doctorScheduleService;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public BedRecommendationDto recommendOptimalBed(Long preferredWardId, SeverityLevel severity) {
        SeverityLevel level = severity != null ? severity : SeverityLevel.MEDIUM;
        List<WardAvailabilityDto> wards = bedService.getWardAvailability();
        List<WardAvailabilityDto> withOpenBeds = wards.stream()
                .filter(w -> w.availableBeds() > 0)
                .toList();
        if (withOpenBeds.isEmpty()) {
            throw new ConflictException("No available beds across any hospital ward");
        }

        if (preferredWardId != null) {
            for (WardAvailabilityDto w : withOpenBeds) {
                if (w.wardId().equals(preferredWardId)) {
                    return new BedRecommendationDto(
                            w.wardId(),
                            w.wardName(),
                            w.wardType(),
                            w.availableBeds(),
                            level,
                            "Selected requested ward (" + w.wardName() + ") with " + w.availableBeds() + " available bed(s)"
                    );
                }
            }
        }

        List<WardType> priorityOrder = switch (level) {
            case CRITICAL -> List.of(WardType.ICU, WardType.EMERGENCY, WardType.GENERAL, WardType.PRIVATE, WardType.MATERNITY);
            case HIGH -> List.of(WardType.EMERGENCY, WardType.ICU, WardType.GENERAL, WardType.PRIVATE, WardType.MATERNITY);
            case MEDIUM, LOW -> List.of(WardType.GENERAL, WardType.PRIVATE, WardType.MATERNITY, WardType.EMERGENCY, WardType.ICU);
        };

        for (WardType targetType : priorityOrder) {
            for (WardAvailabilityDto w : withOpenBeds) {
                if (w.wardType() == targetType) {
                    String reason = switch (level) {
                        case CRITICAL -> "CRITICAL severity prioritized for " + w.wardType() + " ward (" + w.availableBeds() + " free)";
                        case HIGH -> "HIGH severity prioritized for " + w.wardType() + " ward (" + w.availableBeds() + " free)";
                        case MEDIUM, LOW -> level.name() + " severity routed to " + w.wardType() + " ward, preserving ICU/Emergency capacity";
                    };
                    return new BedRecommendationDto(w.wardId(), w.wardName(), w.wardType(), w.availableBeds(), level, reason);
                }
            }
        }

        WardAvailabilityDto fallback = withOpenBeds.get(0);
        return new BedRecommendationDto(
                fallback.wardId(),
                fallback.wardName(),
                fallback.wardType(),
                fallback.availableBeds(),
                level,
                "Assigned first ward with open bed capacity"
        );
    }

    @Transactional(readOnly = true)
    public List<DoctorRecommendationDto> recommendDoctorsForDepartment(Long departmentId, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<Doctor> candidates = doctorRepository
                .searchDoctors(departmentId, true, null, null, PageRequest.of(0, 50))
                .getContent();

        List<DoctorRecommendationDto> recommendations = new ArrayList<>();
        for (Doctor doc : candidates) {
            DoctorSlotsResponse slotsResponse = doctorScheduleService.getAvailableSlots(doc.getId(), targetDate);
            if (!slotsResponse.doctorAvailable() || slotsResponse.onLeave()) {
                continue;
            }
            List<TimeSlotDto> openSlots = slotsResponse.slots().stream()
                    .filter(TimeSlotDto::available)
                    .toList();
            if (openSlots.isEmpty()) {
                continue;
            }

            long booked = appointmentRepository.countByDoctorIdAndAppointmentDateAndStatusIn(
                    doc.getId(), targetDate, AppointmentService.SLOT_BLOCKING_STATUSES
            );
            int maxDaily = doc.getMaxDailyAppointments() != null && doc.getMaxDailyAppointments() > 0
                    ? doc.getMaxDailyAppointments()
                    : 20;
            if (booked >= maxDaily) {
                continue;
            }

            double utilizationPct = Math.round(((double) booked / maxDaily) * 1000.0) / 10.0;
            String reason = String.format(
                    "Daily load: %d/%d booked (%.1f%%), %d open slot(s) on %s",
                    booked, maxDaily, utilizationPct, openSlots.size(), targetDate
            );
            recommendations.add(new DoctorRecommendationDto(
                    doc.getId(),
                    doc.getDoctorCode(),
                    doc.getUser().getFullName(),
                    doc.getDepartment().getName(),
                    targetDate,
                    booked,
                    maxDaily,
                    openSlots.size(),
                    openSlots.get(0).startTime().toString(),
                    utilizationPct,
                    reason
            ));
        }

        recommendations.sort(
                Comparator.comparingDouble(DoctorRecommendationDto::utilizationPercent)
                        .thenComparingInt((DoctorRecommendationDto d) -> -d.openSlotsCount())
        );
        return recommendations;
    }

    @Transactional
    public Object allocateResource(AllocateResourceRequest request, CustomUserDetails actor, String ipAddress) {
        String type = request.resourceType().trim().toUpperCase();
        if ("BED".equals(type)) {
            if (request.admissionId() == null) {
                throw new BadRequestException("admissionId is required when resourceType is BED");
            }
            Long chosenWardId = request.preferredWardId();
            if (chosenWardId == null && request.bedId() == null) {
                BedRecommendationDto rec = recommendOptimalBed(null, request.severity());
                chosenWardId = rec.wardId();
            }
            return bedService.allocateBed(
                    new AllocateBedRequest(
                            request.admissionId(),
                            chosenWardId,
                            request.bedId(),
                            request.severity(),
                            request.notes()
                    ),
                    actor,
                    ipAddress
            );
        }

        if ("EQUIPMENT".equals(type)) {
            if (request.equipmentId() == null) {
                throw new BadRequestException("equipmentId is required when resourceType is EQUIPMENT");
            }
            return equipmentService.allocateEquipment(
                    request.equipmentId(),
                    new AllocateEquipmentRequest(
                            request.patientId(),
                            request.departmentId(),
                            null,
                            request.purpose()
                    ),
                    actor,
                    ipAddress
            );
        }

        throw new BadRequestException("Unsupported resourceType: " + request.resourceType() + " (expected BED or EQUIPMENT)");
    }
}
