package com.mediintel.service;

import com.mediintel.dto.schedule.*;
import com.mediintel.entity.*;
import com.mediintel.exception.BadRequestException;
import com.mediintel.exception.ConflictException;
import com.mediintel.exception.ResourceNotFoundException;
import com.mediintel.repository.AppointmentRepository;
import com.mediintel.repository.DoctorLeaveRepository;
import com.mediintel.repository.DoctorRepository;
import com.mediintel.repository.DoctorScheduleRepository;
import com.mediintel.security.CustomUserDetails;
import com.mediintel.util.RequestUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class DoctorScheduleService {

    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorLeaveRepository leaveRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;

    public DoctorScheduleService(
            DoctorScheduleRepository scheduleRepository,
            DoctorLeaveRepository leaveRepository,
            DoctorRepository doctorRepository,
            AppointmentRepository appointmentRepository,
            AuditService auditService
    ) {
        this.scheduleRepository = scheduleRepository;
        this.leaveRepository = leaveRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DoctorScheduleDto> getDoctorSchedules(Long doctorId) {
        ensureDoctorExists(doctorId);
        return scheduleRepository.findByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId)
                .stream()
                .map(DoctorScheduleDto::from)
                .toList();
    }

    @Transactional
    public DoctorScheduleDto createSchedule(SaveDoctorScheduleRequest request, CustomUserDetails actor, String ipAddress) {
        Doctor doctor = findDoctor(request.doctorId());
        enforceAdminOrOwner(doctor, actor);
        validateScheduleTimes(request.startTime(), request.endTime());

        boolean active = request.isActive() != null ? request.isActive() : true;
        if (active) {
            ensureNoScheduleOverlap(doctor.getId(), request.dayOfWeek(), request.startTime(), request.endTime(), null);
        }

        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setDoctor(doctor);
        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        schedule.setSlotDurationMinutes(request.slotDurationMinutes() != null ? request.slotDurationMinutes() : 30);
        schedule.setIsActive(active);
        DoctorSchedule saved = scheduleRepository.save(schedule);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_DOCTOR_SCHEDULE",
                "DOCTOR_SCHEDULE",
                String.valueOf(saved.getId()),
                "Added schedule " + saved.getDayOfWeek() + " " + saved.getStartTime() + "-" + saved.getEndTime(),
                ipAddress
        );
        return DoctorScheduleDto.from(saved);
    }

    @Transactional
    public DoctorScheduleDto updateSchedule(Long id, SaveDoctorScheduleRequest request, CustomUserDetails actor, String ipAddress) {
        DoctorSchedule schedule = scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with id: " + id));
        Doctor doctor = schedule.getDoctor();
        enforceAdminOrOwner(doctor, actor);
        validateScheduleTimes(request.startTime(), request.endTime());

        boolean active = request.isActive() != null ? request.isActive() : schedule.getIsActive();
        if (active) {
            ensureNoScheduleOverlap(doctor.getId(), request.dayOfWeek(), request.startTime(), request.endTime(), schedule.getId());
        }

        schedule.setDayOfWeek(request.dayOfWeek());
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        if (request.slotDurationMinutes() != null) {
            schedule.setSlotDurationMinutes(request.slotDurationMinutes());
        }
        schedule.setIsActive(active);
        DoctorSchedule saved = scheduleRepository.save(schedule);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "UPDATE_DOCTOR_SCHEDULE",
                "DOCTOR_SCHEDULE",
                String.valueOf(saved.getId()),
                "Updated schedule " + saved.getDayOfWeek() + " " + saved.getStartTime() + "-" + saved.getEndTime(),
                ipAddress
        );
        return DoctorScheduleDto.from(saved);
    }

    @Transactional
    public void deleteSchedule(Long id, CustomUserDetails actor, String ipAddress) {
        DoctorSchedule schedule = scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with id: " + id));
        enforceAdminOrOwner(schedule.getDoctor(), actor);
        scheduleRepository.delete(schedule);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "DELETE_DOCTOR_SCHEDULE",
                "DOCTOR_SCHEDULE",
                String.valueOf(id),
                "Deleted schedule for doctor " + schedule.getDoctor().getDoctorCode(),
                ipAddress
        );
    }

    @Transactional(readOnly = true)
    public List<DoctorLeaveDto> getDoctorLeaves(Long doctorId) {
        ensureDoctorExists(doctorId);
        return leaveRepository.findByDoctorIdOrderByLeaveDateDesc(doctorId)
                .stream()
                .map(DoctorLeaveDto::from)
                .toList();
    }

    @Transactional
    public DoctorLeaveDto createLeave(CreateDoctorLeaveRequest request, CustomUserDetails actor, String ipAddress) {
        Doctor doctor = findDoctor(request.doctorId());
        enforceAdminOrOwner(doctor, actor);

        Optional<DoctorLeave> existingOpt = leaveRepository.findByDoctorIdAndLeaveDate(doctor.getId(), request.leaveDate());
        DoctorLeave leave;
        if (existingOpt.isPresent()) {
            leave = existingOpt.get();
            if (leave.getStatus() == LeaveStatus.APPROVED) {
                throw new ConflictException("Leave is already registered for date " + request.leaveDate());
            }
            leave.setStatus(LeaveStatus.APPROVED);
            leave.setReason(RequestUtils.trimToNull(request.reason()));
        } else {
            leave = new DoctorLeave();
            leave.setDoctor(doctor);
            leave.setLeaveDate(request.leaveDate());
            leave.setReason(RequestUtils.trimToNull(request.reason()));
            leave.setStatus(LeaveStatus.APPROVED);
        }

        DoctorLeave saved = leaveRepository.save(leave);
        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CREATE_DOCTOR_LEAVE",
                "DOCTOR_LEAVE",
                String.valueOf(saved.getId()),
                "Registered leave on " + saved.getLeaveDate() + " for " + doctor.getDoctorCode(),
                ipAddress
        );
        return DoctorLeaveDto.from(saved);
    }

    @Transactional
    public DoctorLeaveDto cancelLeave(Long leaveId, CustomUserDetails actor, String ipAddress) {
        DoctorLeave leave = leaveRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave record not found with id: " + leaveId));
        enforceAdminOrOwner(leave.getDoctor(), actor);
        leave.setStatus(LeaveStatus.CANCELLED);
        DoctorLeave saved = leaveRepository.save(leave);

        auditService.log(
                actor.getUserId(),
                actor.getUsername(),
                actor.getRole().name(),
                "CANCEL_DOCTOR_LEAVE",
                "DOCTOR_LEAVE",
                String.valueOf(saved.getId()),
                "Cancelled leave on " + saved.getLeaveDate(),
                ipAddress
        );
        return DoctorLeaveDto.from(saved);
    }

    @Transactional(readOnly = true)
    public DoctorSlotsResponse getAvailableSlots(Long doctorId, LocalDate date) {
        Doctor doctor = findDoctor(doctorId);
        boolean onLeave = leaveRepository.existsByDoctorIdAndLeaveDateAndStatus(doctorId, date, LeaveStatus.APPROVED);
        boolean doctorAvailable = Boolean.TRUE.equals(doctor.getIsAvailable());

        if (!doctorAvailable || onLeave) {
            return new DoctorSlotsResponse(
                    doctor.getId(),
                    doctor.getUser().getFullName(),
                    date,
                    doctorAvailable,
                    onLeave,
                    List.of()
            );
        }

        List<DoctorSchedule> schedules = scheduleRepository
                .findByDoctorIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(doctorId, date.getDayOfWeek());
        List<Appointment> booked = appointmentRepository.findByDoctorIdAndAppointmentDateAndStatusIn(
                doctorId, date, AppointmentService.SLOT_BLOCKING_STATUSES);

        List<TimeSlotDto> slots = new ArrayList<>();
        for (DoctorSchedule schedule : schedules) {
            int duration = schedule.getSlotDurationMinutes();
            LocalTime cursor = schedule.getStartTime();
            while (!cursor.plusMinutes(duration).isAfter(schedule.getEndTime())) {
                LocalTime slotEnd = cursor.plusMinutes(duration);
                LocalTime slotStart = cursor;
                boolean overlapsBooked = booked.stream().anyMatch(appt ->
                        slotStart.isBefore(appt.getEndTime()) && slotEnd.isAfter(appt.getStartTime()));
                slots.add(new TimeSlotDto(slotStart, slotEnd, !overlapsBooked));
                cursor = slotEnd;
            }
        }

        return new DoctorSlotsResponse(
                doctor.getId(),
                doctor.getUser().getFullName(),
                date,
                true,
                false,
                slots
        );
    }

    private void validateScheduleTimes(LocalTime startTime, LocalTime endTime) {
        if (!endTime.isAfter(startTime)) {
            throw new BadRequestException("End time must be after start time");
        }
    }

    private void ensureNoScheduleOverlap(
            Long doctorId,
            DayOfWeek dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            Long excludeScheduleId
    ) {
        List<DoctorSchedule> existing = scheduleRepository
                .findByDoctorIdAndDayOfWeekAndIsActiveTrueOrderByStartTimeAsc(doctorId, dayOfWeek);
        for (DoctorSchedule item : existing) {
            if (excludeScheduleId != null && item.getId().equals(excludeScheduleId)) {
                continue;
            }
            if (startTime.isBefore(item.getEndTime()) && endTime.isAfter(item.getStartTime())) {
                throw new ConflictException("Schedule overlaps with existing shift: "
                        + item.getStartTime() + " - " + item.getEndTime());
            }
        }
    }

    private Doctor findDoctor(Long doctorId) {
        return doctorRepository.findWithDetailsById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found with id: " + doctorId));
    }

    private void ensureDoctorExists(Long doctorId) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found with id: " + doctorId);
        }
    }

    private void enforceAdminOrOwner(Doctor doctor, CustomUserDetails actor) {
        if (actor.getRole() == Role.ADMIN) {
            return;
        }
        if (actor.getRole() == Role.DOCTOR && doctor.getUser().getId().equals(actor.getUserId())) {
            return;
        }
        throw new AccessDeniedException("Only an administrator or the doctor themselves can manage this schedule");
    }
}
