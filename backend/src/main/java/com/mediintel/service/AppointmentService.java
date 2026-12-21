package com.mediintel.service;

import com.mediintel.dto.PagedResponse;
import com.mediintel.dto.appointment.*;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Year;
import java.util.List;
import java.util.Set;

@Service
public class AppointmentService {

    public static final int MAX_ACTIVE_APPOINTMENTS_PER_PATIENT = 4;
    public static final Set<AppointmentStatus> ACTIVE_APPOINTMENT_STATUSES =
            Set.of(AppointmentStatus.SCHEDULED, AppointmentStatus.CONFIRMED);
    public static final Set<AppointmentStatus> SLOT_BLOCKING_STATUSES =
            Set.of(AppointmentStatus.SCHEDULED, AppointmentStatus.CONFIRMED, AppointmentStatus.COMPLETED);

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            PatientRepository patientRepository,
            DoctorRepository doctorRepository,
            DoctorScheduleRepository scheduleRepository,
            DoctorLeaveRepository leaveRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.doctorRepository = doctorRepository;
        this.scheduleRepository = scheduleRepository;
        this.leaveRepository = leaveRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional
    public AppointmentDto bookAppointment(BookAppointmentRequest request, CustomUserDetails actor, String ipAddress) {
        Patient patient = resolvePatientForBooking(request.patientId(), actor);
        Doctor doctor = doctorRepository.findWithDetailsById(request.doctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + request.doctorId()));

        if (!Boolean.TRUE.equals(doctor.getIsAvailable())) {
            throw new BadRequestException("Selected doctor is currently unavailable for appointments");
        }
        LocalDate date = request.appointmentDate();
        if (date.isBefore(LocalDate.now())) {
            throw new BadRequestException("Appointment date cannot be in the past");
        }
        if (leaveRepository.existsByDoctorIdAndLeaveDateAndStatus(doctor.getId(), date, LeaveStatus.APPROVED)) {
            throw new BadRequestException("Doctor is on approved leave on " + date);
        }

        List<DoctorSchedule> schedules = scheduleRepository
                .findByDoctorIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(doctor.getId(), date.getDayOfWeek());
        if (schedules.isEmpty()) {
            throw new BadRequestException("Doctor does not have an active schedule on " + date.getDayOfWeek());
        }

        LocalTime startTime = request.startTime();
        LocalTime endTime = resolveAndValidateSlotEndTime(schedules, startTime, request.endTime());

        long patientActiveCount = appointmentRepository.countByPatientIdAndStatusIn(
                patient.getId(), ACTIVE_APPOINTMENT_STATUSES);
        if (patientActiveCount >= MAX_ACTIVE_APPOINTMENTS_PER_PATIENT) {
            throw new BadRequestException("Maximum of " + MAX_ACTIVE_APPOINTMENTS_PER_PATIENT
                    + " active appointments per patient reached");
        }

        long doctorDayCount = appointmentRepository.countByDoctorIdAndAppointmentDateAndStatusIn(
                doctor.getId(), date, SLOT_BLOCKING_STATUSES);
        if (doctorDayCount >= doctor.getMaxDailyAppointments()) {
            throw new ConflictException("Doctor has reached maximum daily appointments for " + date);
        }

        if (appointmentRepository.existsPatientTimeConflict(
                patient.getId(), date, startTime, endTime, ACTIVE_APPOINTMENT_STATUSES)) {
            throw new ConflictException("Patient already has an overlapping active appointment on " + date);
        }

        if (appointmentRepository.existsDoctorTimeConflict(
                doctor.getId(), date, startTime, endTime, SLOT_BLOCKING_STATUSES)) {
            throw new ConflictException("Selected time slot is already booked for this doctor");
        }

        User bookedBy = userRepository.findById(actor.getUserId()).orElse(null);

        Appointment appointment = new Appointment();
        appointment.setAppointmentCode(generateUniqueAppointmentCode());
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setDepartment(doctor.getDepartment());
        appointment.setAppointmentDate(date);
        appointment.setStartTime(startTime);
        appointment.setEndTime(endTime);
        appointment.setStatus(AppointmentStatus.SCHEDULED);
        appointment.setReason(RequestUtils.trimToNull(request.reason()));
        appointment.setBookedByUser(bookedBy);
        appointment.setActiveSlotFlag((byte) 1);

        Appointment saved = appointmentRepository.save(appointment);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "BOOK_APPOINTMENT",
                "APPOINTMENT",
                String.valueOf(saved.getId()),
                "Booked " + saved.getAppointmentCode() + " for " + patient.getPatientCode() + " with " + doctor.getDoctorCode(),
                ipAddress
        );
        return AppointmentDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AppointmentDto> listAppointments(
            Long patientId,
            Long doctorId,
            Long departmentId,
            AppointmentStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            CustomUserDetails actor,
            Pageable pageable
    ) {
        Long scopedPatientId = patientId;
        Long scopedDoctorId = doctorId;

        if (actor.getRole() == Role.PATIENT) {
            Patient pat = patientRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
            scopedPatientId = pat.getId();
        } else if (actor.getRole() == Role.DOCTOR) {
            Doctor doc = doctorRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
            scopedDoctorId = doc.getId();
        }

        Page<AppointmentDto> page = appointmentRepository
                .searchAppointments(scopedPatientId, scopedDoctorId, departmentId, status, fromDate, toDate, pageable)
                .map(AppointmentDto::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public AppointmentDto getAppointmentById(Long id, CustomUserDetails actor) {
        Appointment appointment = appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + id));
        enforceReadAccess(appointment, actor);
        return AppointmentDto.from(appointment);
    }

    @Transactional
    public AppointmentDto cancelAppointment(
            Long id,
            CancelAppointmentRequest request,
            CustomUserDetails actor,
            String ipAddress
    ) {
        Appointment appointment = appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + id));
        enforceCancelAccess(appointment, actor);

        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new BadRequestException("Completed appointments cannot be cancelled");
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BadRequestException("Appointment is already cancelled");
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setActiveSlotFlag(null);
        appointment.setCancellationReason(request != null ? RequestUtils.trimToNull(request.cancellationReason()) : null);
        Appointment saved = appointmentRepository.save(appointment);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CANCEL_APPOINTMENT",
                "APPOINTMENT",
                String.valueOf(saved.getId()),
                "Cancelled " + saved.getAppointmentCode(),
                ipAddress
        );
        return AppointmentDto.from(saved);
    }

    @Transactional
    public AppointmentDto updateAppointmentStatus(
            Long id,
            UpdateAppointmentStatusRequest request,
            CustomUserDetails actor,
            String ipAddress
    ) {
        Appointment appointment = appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + id));

        if (actor.getRole() == Role.DOCTOR
                && !appointment.getDoctor().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Doctors can only update status of their own appointments");
        }
        if (appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new BadRequestException("Cancelled appointments cannot be transitioned");
        }
        if (request.status() == AppointmentStatus.CANCELLED) {
            appointment.setActiveSlotFlag(null);
        } else if (request.status() == AppointmentStatus.NO_SHOW) {
            appointment.setActiveSlotFlag(null);
        } else {
            appointment.setActiveSlotFlag((byte) 1);
        }

        appointment.setStatus(request.status());
        Appointment saved = appointmentRepository.save(appointment);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_APPOINTMENT_STATUS",
                "APPOINTMENT",
                String.valueOf(saved.getId()),
                "Updated " + saved.getAppointmentCode() + " status to " + saved.getStatus(),
                ipAddress
        );
        return AppointmentDto.from(saved);
    }

    private Patient resolvePatientForBooking(Long requestedPatientId, CustomUserDetails actor) {
        if (actor.getRole() == Role.PATIENT) {
            Patient own = patientRepository.findByUserId(actor.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
            if (requestedPatientId != null && !own.getId().equals(requestedPatientId)) {
                throw new AccessDeniedException("Patients can only book appointments for themselves");
            }
            return own;
        }
        if (requestedPatientId == null) {
            throw new BadRequestException("patientId is required when booking on behalf of a patient");
        }
        return patientRepository.findWithUserById(requestedPatientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + requestedPatientId));
    }

    private LocalTime resolveAndValidateSlotEndTime(
            List<DoctorSchedule> schedules,
            LocalTime startTime,
            LocalTime requestedEndTime
    ) {
        for (DoctorSchedule schedule : schedules) {
            LocalTime candidateEnd = requestedEndTime != null
                    ? requestedEndTime
                    : startTime.plusMinutes(schedule.getSlotDurationMinutes());
            if (!candidateEnd.isAfter(startTime)) {
                throw new BadRequestException("Appointment end time must be after start time");
            }
            if (!startTime.isBefore(schedule.getStartTime()) && !candidateEnd.isAfter(schedule.getEndTime())) {
                return candidateEnd;
            }
        }
        throw new BadRequestException("Requested time falls outside the doctor's active working hours");
    }

    private void enforceReadAccess(Appointment appointment, CustomUserDetails actor) {
        if (actor.getRole() == Role.PATIENT
                && !appointment.getPatient().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Patients can only view their own appointments");
        }
        if (actor.getRole() == Role.DOCTOR
                && !appointment.getDoctor().getUser().getId().equals(actor.getUserId())) {
            throw new AccessDeniedException("Doctors can only view their own appointments");
        }
    }

    private void enforceCancelAccess(Appointment appointment, CustomUserDetails actor) {
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.STAFF) {
            return;
        }
        if (actor.getRole() == Role.PATIENT
                && appointment.getPatient().getUser().getId().equals(actor.getUserId())) {
            return;
        }
        if (actor.getRole() == Role.DOCTOR
                && appointment.getDoctor().getUser().getId().equals(actor.getUserId())) {
            return;
        }
        throw new AccessDeniedException("Not authorized to cancel this appointment");
    }

    private String generateUniqueAppointmentCode() {
        long sequence = appointmentRepository.count() + 1;
        String year = String.valueOf(Year.now().getValue());
        String candidate;
        do {
            candidate = String.format("APT-%s-%04d", year, sequence);
            sequence++;
        } while (appointmentRepository.existsByAppointmentCode(candidate));
        return candidate;
    }
}
