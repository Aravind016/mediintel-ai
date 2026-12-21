package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.medical.*;
import com.mediintel.entity.*;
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
import java.util.ArrayList;
import java.util.List;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final AdmissionRepository admissionRepository;
    private final AuditService auditService;

    public MedicalRecordService(
            MedicalRecordRepository medicalRecordRepository,
            PrescriptionRepository prescriptionRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            AppointmentRepository appointmentRepository,
            AdmissionRepository admissionRepository,
            AuditService auditService
    ) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.admissionRepository = admissionRepository;
        this.auditService = auditService;
    }

    @Transactional
    public MedicalRecordDto createRecord(CreateMedicalRecordRequest request, CustomUserDetails actor, String ipAddress) {
        Doctor doctor = doctorRepository.findByUserId(actor.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Only registered doctors can create medical records"));
        Patient patient = patientRepository.findWithUserById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + request.patientId()));

        Appointment appointment = request.appointmentId() != null
                ? appointmentRepository.findById(request.appointmentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + request.appointmentId()))
                : null;
        Admission admission = request.admissionId() != null
                ? admissionRepository.findById(request.admissionId())
                        .orElseThrow(() -> new ResourceNotFoundException("Admission not found with id: " + request.admissionId()))
                : null;

        MedicalRecord record = new MedicalRecord();
        record.setRecordCode(generateUniqueRecordCode());
        record.setPatient(patient);
        record.setDoctor(doctor);
        record.setAppointment(appointment);
        record.setAdmission(admission);
        record.setVisitDate(LocalDateTime.now());
        record.setSymptoms(RequestUtils.trimToNull(request.symptoms()));
        record.setDiagnosis(request.diagnosis().trim());
        record.setTreatmentPlan(RequestUtils.trimToNull(request.treatmentPlan()));
        record.setClinicalNotes(RequestUtils.trimToNull(request.clinicalNotes()));
        record.setVitalsSummary(RequestUtils.trimToNull(request.vitalsSummary()));
        record.setFollowUpDate(request.followUpDate());

        MedicalRecord saved = medicalRecordRepository.save(record);

        List<PrescriptionDto> rxDtos = new ArrayList<>();
        if (request.prescriptions() != null) {
            for (CreatePrescriptionRequest rxReq : request.prescriptions()) {
                Prescription rx = savePrescription(saved, patient, doctor, rxReq);
                rxDtos.add(PrescriptionDto.from(rx));
            }
        }

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_MEDICAL_RECORD",
                "MEDICAL_RECORD",
                String.valueOf(saved.getId()),
                "Created medical record " + saved.getRecordCode() + " for " + patient.getPatientCode(),
                ipAddress
        );
        return MedicalRecordDto.from(saved, rxDtos);
    }

    @Transactional
    public MedicalRecordDto updateRecord(
            Long recordId,
            UpdateMedicalRecordRequest request,
            CustomUserDetails actor,
            String ipAddress
    ) {
        MedicalRecord record = medicalRecordRepository.findWithDetailsById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Medical record not found with id: " + recordId));

        if (!record.getDoctor().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Only the authoring doctor can modify this medical record");
        }

        if (request.symptoms() != null) {
            record.setSymptoms(RequestUtils.trimToNull(request.symptoms()));
        }
        if (request.diagnosis() != null && !request.diagnosis().isBlank()) {
            record.setDiagnosis(request.diagnosis().trim());
        }
        if (request.treatmentPlan() != null) {
            record.setTreatmentPlan(RequestUtils.trimToNull(request.treatmentPlan()));
        }
        if (request.clinicalNotes() != null) {
            record.setClinicalNotes(RequestUtils.trimToNull(request.clinicalNotes()));
        }
        if (request.vitalsSummary() != null) {
            record.setVitalsSummary(RequestUtils.trimToNull(request.vitalsSummary()));
        }
        if (request.followUpDate() != null) {
            record.setFollowUpDate(request.followUpDate());
        }

        MedicalRecord saved = medicalRecordRepository.save(record);
        List<PrescriptionDto> rxDtos = prescriptionRepository.findByMedicalRecordIdOrderByIdAsc(saved.getId())
                .stream().map(PrescriptionDto::from).toList();

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_MEDICAL_RECORD",
                "MEDICAL_RECORD",
                String.valueOf(saved.getId()),
                "Updated medical record " + saved.getRecordCode(),
                ipAddress
        );
        return MedicalRecordDto.from(saved, rxDtos);
    }

    @Transactional
    public PrescriptionDto addPrescription(
            Long recordId,
            CreatePrescriptionRequest request,
            CustomUserDetails actor,
            String ipAddress
    ) {
        MedicalRecord record = medicalRecordRepository.findWithDetailsById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Medical record not found with id: " + recordId));
        if (!record.getDoctor().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Only the authoring doctor can add prescriptions to this record");
        }

        Prescription saved = savePrescription(record, record.getPatient(), record.getDoctor(), request);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ADD_PRESCRIPTION",
                "PRESCRIPTION",
                String.valueOf(saved.getId()),
                "Added prescription " + saved.getMedicationName() + " to " + record.getRecordCode(),
                ipAddress
        );
        return PrescriptionDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<MedicalRecordDto> listRecords(
            Long patientId,
            Long doctorId,
            CustomUserDetails actor,
            Pageable pageable
    ) {
        Long scopedPatientId = patientId;
        Long scopedDoctorId = doctorId;
        if (actor.getRole() == Role.PATIENT) {
            Patient own = patientRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
            scopedPatientId = own.getId();
        } else if (actor.getRole() == Role.DOCTOR) {
            Doctor ownDoc = doctorRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
            scopedDoctorId = ownDoc.getId();
        }
        Page<MedicalRecordDto> page = medicalRecordRepository
                .searchRecords(scopedPatientId, scopedDoctorId, pageable)
                .map(rec -> MedicalRecordDto.from(
                        rec,
                        prescriptionRepository.findByMedicalRecordIdOrderByIdAsc(rec.getId())
                                .stream().map(PrescriptionDto::from).toList()
                ));
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public MedicalRecordDto getRecordById(Long id, CustomUserDetails actor) {
        MedicalRecord record = medicalRecordRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medical record not found with id: " + id));
        if (actor.getRole() == Role.PATIENT
                && !record.getPatient().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Patients can only access their own medical records");
        }
        if (actor.getRole() == Role.DOCTOR
                && !record.getDoctor().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Doctors can only view medical records for their own consultations");
        }
        List<PrescriptionDto> rxDtos = prescriptionRepository.findByMedicalRecordIdOrderByIdAsc(record.getId())
                .stream().map(PrescriptionDto::from).toList();
        return MedicalRecordDto.from(record, rxDtos);
    }

    private Prescription savePrescription(
            MedicalRecord record,
            Patient patient,
            Doctor doctor,
            CreatePrescriptionRequest req
    ) {
        Prescription rx = new Prescription();
        rx.setMedicalRecord(record);
        rx.setPatient(patient);
        rx.setDoctor(doctor);
        rx.setMedicationName(req.medicationName().trim());
        rx.setDosage(req.dosage().trim());
        rx.setFrequency(req.frequency().trim());
        rx.setDurationDays(req.durationDays());
        rx.setInstructions(RequestUtils.trimToNull(req.instructions()));
        rx.setPrescribedAt(LocalDateTime.now());
        return prescriptionRepository.save(rx);
    }

    private String generateUniqueRecordCode() {
        long sequence = medicalRecordRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("REC-%s-%04d", year, sequence);
            sequence++;
        } while (medicalRecordRepository.existsByRecordCode(candidate));
        return candidate;
    }
}
