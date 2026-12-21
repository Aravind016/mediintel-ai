package com.mediintel.dto.appointment;

import com.mediintel.entity.Appointment;
import com.mediintel.entity.AppointmentStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentDto(
        Long id,
        String appointmentCode,
        Long patientId,
        String patientCode,
        String patientName,
        Long doctorId,
        String doctorCode,
        String doctorName,
        Long departmentId,
        String departmentName,
        LocalDate appointmentDate,
        LocalTime startTime,
        LocalTime endTime,
        AppointmentStatus status,
        String reason,
        String cancellationReason,
        Instant createdAt,
        Instant updatedAt
) {
    public static AppointmentDto from(Appointment a) {
        return new AppointmentDto(
                a.getId(),
                a.getAppointmentCode(),
                a.getPatient().getId(),
                a.getPatient().getPatientCode(),
                a.getPatient().getUser().getFullName(),
                a.getDoctor().getId(),
                a.getDoctor().getDoctorCode(),
                a.getDoctor().getUser().getFullName(),
                a.getDepartment().getId(),
                a.getDepartment().getName(),
                a.getAppointmentDate(),
                a.getStartTime(),
                a.getEndTime(),
                a.getStatus(),
                a.getReason(),
                a.getCancellationReason(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
