package com.mediintel.dto.doctor;

public record DoctorWorkloadDto(
        Long doctorId,
        String doctorCode,
        String fullName,
        String departmentName,
        String specialization,
        Boolean isAvailable,
        Integer maxDailyAppointments,
        long upcomingAppointments,
        long completedAppointments,
        long cancelledAppointments
) {
}
