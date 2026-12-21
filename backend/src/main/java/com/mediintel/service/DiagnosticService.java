package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.diagnostics.*;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;

@Service
public class DiagnosticService {

    private final DiagnosticTestRepository testRepository;
    private final LabReportRepository reportRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final StaffRepository staffRepository;
    private final AuditService auditService;

    public DiagnosticService(
            DiagnosticTestRepository testRepository,
            LabReportRepository reportRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            StaffRepository staffRepository,
            AuditService auditService
    ) {
        this.testRepository = testRepository;
        this.reportRepository = reportRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.staffRepository = staffRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<StaffDto> listStaff(StaffType staffType) {
        List<Staff> list = staffType != null
                ? staffRepository.findByStaffType(staffType)
                : staffRepository.findAllByOrderByIdAsc();
        return list.stream().map(StaffDto::from).toList();
    }

    @Transactional
    public DiagnosticTestDto orderTest(CreateDiagnosticTestRequest request, CustomUserDetails actor, String ipAddress) {
        Patient patient = patientRepository.findWithUserById(request.patientId())
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + request.patientId()));

        Doctor doctor;
        if (actor.getRole() == Role.DOCTOR) {
            doctor = doctorRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        } else {
            if (request.orderedByDoctorId() == null) {
                throw new BadRequestException("orderedByDoctorId is required");
            }
            doctor = doctorRepository.findWithDetailsById(request.orderedByDoctorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + request.orderedByDoctorId()));
        }

        DiagnosticTest test = new DiagnosticTest();
        test.setTestCode(generateUniqueTestCode());
        test.setPatient(patient);
        test.setOrderedByDoctor(doctor);
        test.setTestName(request.testName().trim());
        test.setTestCategory(request.testCategory().trim());
        test.setPriority(request.priority() != null ? request.priority() : TestPriority.ROUTINE);
        test.setStatus(DiagnosticStatus.ORDERED);
        test.setOrderedAt(LocalDateTime.now());
        test.setNotes(RequestUtils.trimToNull(request.notes()));
        test.setCost(request.cost() != null ? request.cost() : BigDecimal.ZERO);

        DiagnosticTest saved = testRepository.save(test);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ORDER_DIAGNOSTIC_TEST",
                "DIAGNOSTIC_TEST",
                String.valueOf(saved.getId()),
                "Ordered test " + saved.getTestCode() + " (" + saved.getTestName() + ")",
                ipAddress
        );
        return DiagnosticTestDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<DiagnosticTestDto> listTests(
            Long patientId,
            DiagnosticStatus status,
            TestPriority priority,
            CustomUserDetails actor,
            Pageable pageable
    ) {
        Long scopedPatientId = patientId;
        Long scopedDoctorId = null;
        if (actor.getRole() == Role.PATIENT) {
            Patient pat = patientRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
            scopedPatientId = pat.getId();
        } else if (actor.getRole() == Role.DOCTOR) {
            Doctor doc = doctorRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
            scopedDoctorId = doc.getId();
        }
        Page<DiagnosticTestDto> page = testRepository
                .searchTests(scopedPatientId, scopedDoctorId, status, priority, pageable)
                .map(DiagnosticTestDto::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public DiagnosticTestDto assignStaff(Long testId, AssignTestRequest request, CustomUserDetails actor, String ipAddress) {
        DiagnosticTest test = testRepository.findWithDetailsById(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic test not found with id: " + testId));
        Staff staff = staffRepository.findById(request.staffId())
                .orElseThrow(() -> new ResourceNotFoundException("Staff member not found with id: " + request.staffId()));

        test.setAssignedStaff(staff);
        DiagnosticTest saved = testRepository.save(test);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "ASSIGN_DIAGNOSTIC_TEST",
                "DIAGNOSTIC_TEST",
                String.valueOf(saved.getId()),
                "Assigned " + saved.getTestCode() + " to " + staff.getStaffCode(),
                ipAddress
        );
        return DiagnosticTestDto.from(saved);
    }

    @Transactional
    public DiagnosticTestDto updateStatus(Long testId, UpdateDiagnosticStatusRequest request, CustomUserDetails actor, String ipAddress) {
        DiagnosticTest test = testRepository.findWithDetailsById(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic test not found with id: " + testId));

        test.setStatus(request.status());
        if (request.status() == DiagnosticStatus.COMPLETED && test.getCompletedAt() == null) {
            test.setCompletedAt(LocalDateTime.now());
        }
        DiagnosticTest saved = testRepository.save(test);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_DIAGNOSTIC_STATUS",
                "DIAGNOSTIC_TEST",
                String.valueOf(saved.getId()),
                "Updated " + saved.getTestCode() + " status to " + saved.getStatus(),
                ipAddress
        );
        return DiagnosticTestDto.from(saved);
    }

    @Transactional
    public LabReportDto uploadReport(Long testId, UploadLabReportRequest request, CustomUserDetails actor, String ipAddress) {
        DiagnosticTest test = testRepository.findWithDetailsById(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic test not found with id: " + testId));
        if (test.getStatus() == DiagnosticStatus.CANCELLED) {
            throw new BadRequestException("Cannot upload report for a cancelled test");
        }
        if (reportRepository.existsByDiagnosticTestId(test.getId())) {
            throw new ConflictException("A lab report has already been uploaded for this test");
        }

        Staff uploader = staffRepository.findByUserId(actor.getUserId()).orElse(test.getAssignedStaff());

        LabReport report = new LabReport();
        report.setDiagnosticTest(test);
        report.setUploadedByStaff(uploader);
        report.setReportTitle(request.reportTitle().trim());
        report.setResultSummary(request.resultSummary().trim());
        report.setFindings(RequestUtils.trimToNull(request.findings()));
        report.setReferenceRange(RequestUtils.trimToNull(request.referenceRange()));
        report.setIsAbnormal(Boolean.TRUE.equals(request.isAbnormal()));
        report.setFilePath(RequestUtils.trimToNull(request.filePath()));
        report.setReportedAt(LocalDateTime.now());
        LabReport savedReport = reportRepository.save(report);

        test.setStatus(DiagnosticStatus.COMPLETED);
        test.setCompletedAt(LocalDateTime.now());
        testRepository.save(test);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPLOAD_LAB_REPORT",
                "LAB_REPORT",
                String.valueOf(savedReport.getId()),
                "Uploaded report for " + test.getTestCode(),
                ipAddress
        );
        return LabReportDto.from(savedReport);
    }

    @Transactional(readOnly = true)
    public LabReportDto getReportByTestId(Long testId, CustomUserDetails actor) {
        LabReport report = reportRepository.findByDiagnosticTestId(testId)
                .orElseThrow(() -> new ResourceNotFoundException("Lab report not found for diagnostic test id: " + testId));
        if (actor.getRole() == Role.PATIENT
                && !report.getDiagnosticTest().getPatient().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Patients can only view their own diagnostic reports");
        }
        if (actor.getRole() == Role.DOCTOR
                && !report.getDiagnosticTest().getOrderedByDoctor().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Doctors can only view reports for diagnostic tests they ordered");
        }
        return LabReportDto.from(report);
    }

    private String generateUniqueTestCode() {
        long sequence = testRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("TST-%s-%04d", year, sequence);
            sequence++;
        } while (testRepository.existsByTestCode(candidate));
        return candidate;
    }
}
