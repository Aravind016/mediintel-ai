package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.admission.AdmissionDto;
import com.mediintel.dto.admission.AdmitPatientRequest;
import com.mediintel.dto.admission.DischargePatientRequest;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.*;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;

@Service
public class AdmissionService {

    private final AdmissionRepository admissionRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final WardRepository wardRepository;
    private final BedRepository bedRepository;
    private final BedAllocationRepository bedAllocationRepository;
    private final UserRepository userRepository;
    private final BedService bedService;
    private final AuditService auditService;

    public AdmissionService(
            AdmissionRepository admissionRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            WardRepository wardRepository,
            BedRepository bedRepository,
            BedAllocationRepository bedAllocationRepository,
            UserRepository userRepository,
            BedService bedService,
            AuditService auditService
    ) {
        this.admissionRepository = admissionRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.wardRepository = wardRepository;
        this.bedRepository = bedRepository;
        this.bedAllocationRepository = bedAllocationRepository;
        this.userRepository = userRepository;
        this.bedService = bedService;
        this.auditService = auditService;
    }

    @Transactional
    public AdmissionDto admitPatient(AdmitPatientRequest request, CustomUserDetails actor, String ipAddress) {
        Patient patient = patientRepository.findWithUserById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + request.patientId()));
        if (admissionRepository.existsByPatientIdAndStatus(patient.getId(), AdmissionStatus.ADMITTED)) {
            throw new ConflictException("Patient " + patient.getPatientCode() + " is already actively admitted");
        }

        Doctor doctor = doctorRepository.findWithDetailsById(request.admittingDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + request.admittingDoctorId()));
        Ward ward = wardRepository.findById(request.wardId())
                .orElseThrow(() -> new ResourceNotFoundException("Ward not found with id: " + request.wardId()));

        Bed lockedBed = bedService.lockAndSelectAvailableBed(request.bedId(), ward.getId());
        User admittedBy = userRepository.findById(actor.getUserId()).orElse(null);

        Admission admission = new Admission();
        admission.setAdmissionCode(generateUniqueAdmissionCode());
        admission.setPatient(patient);
        admission.setAdmittingDoctor(doctor);
        admission.setWard(lockedBed.getWard());
        admission.setBed(lockedBed);
        admission.setSeverity(request.severity());
        admission.setAdmissionDate(LocalDateTime.now());
        admission.setReason(request.reason().trim());
        admission.setStatus(AdmissionStatus.ADMITTED);
        admission.setAdmittedByUser(admittedBy);
        Admission savedAdmission = admissionRepository.save(admission);

        bedService.assignBedToAdmissionInternal(
                lockedBed,
                savedAdmission,
                request.severity(),
                actor.getUserId(),
                "Initial admission allocation"
        );

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ADMIT_PATIENT",
                "ADMISSION",
                String.valueOf(savedAdmission.getId()),
                "Admitted " + patient.getPatientCode() + " to " + lockedBed.getWard().getName() + " (" + lockedBed.getBedNumber() + ")",
                ipAddress
        );
        return AdmissionDto.from(savedAdmission);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AdmissionDto> listAdmissions(
            Long patientId,
            Long wardId,
            AdmissionStatus status,
            SeverityLevel severity,
            CustomUserDetails actor,
            Pageable pageable
    ) {
        Long scopedPatientId = patientId;
        if (actor.getRole() == Role.PATIENT) {
            Patient pat = patientRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
            scopedPatientId = pat.getId();
        }
        Page<AdmissionDto> page = admissionRepository
                .searchAdmissions(scopedPatientId, wardId, status, severity, pageable)
                .map(AdmissionDto::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public AdmissionDto getAdmissionById(Long id, CustomUserDetails actor) {
        Admission admission = admissionRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Admission not found with id: " + id));
        if (actor.getRole() == Role.PATIENT
                && !admission.getPatient().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Patients can only view their own admissions");
        }
        return AdmissionDto.from(admission);
    }

    @Transactional
    public AdmissionDto dischargePatient(
            Long admissionId,
            DischargePatientRequest request,
            CustomUserDetails actor,
            String ipAddress
    ) {
        Admission admission = admissionRepository.findWithDetailsById(admissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Admission not found with id: " + admissionId));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new BadRequestException("Only active ADMITTED patients can be discharged");
        }

        User dischargedBy = userRepository.findById(actor.getUserId()).orElse(null);
        admission.setStatus(AdmissionStatus.DISCHARGED);
        admission.setDischargeDate(LocalDateTime.now());
        admission.setDischargeSummary(request != null ? RequestUtils.trimToNull(request.dischargeSummary()) : null);
        admission.setDischargedByUser(dischargedBy);

        bedAllocationRepository.findByAdmissionIdAndStatus(admission.getId(), AllocationStatus.ACTIVE)
                .ifPresent(allocation -> {
                    Bed lockedBed = bedRepository.findByIdForUpdate(allocation.getBed().getId())
                            .orElse(allocation.getBed());
                    bedService.releaseAllocationInternal(allocation, lockedBed);
                });

        Admission saved = admissionRepository.save(admission);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "DISCHARGE_PATIENT",
                "ADMISSION",
                String.valueOf(saved.getId()),
                "Discharged " + saved.getAdmissionCode() + " and released bed",
                ipAddress
        );
        return AdmissionDto.from(saved);
    }

    private String generateUniqueAdmissionCode() {
        long sequence = admissionRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("ADM-%s-%04d", year, sequence);
            sequence++;
        } while (admissionRepository.existsByAdmissionCode(candidate));
        return candidate;
    }
}
