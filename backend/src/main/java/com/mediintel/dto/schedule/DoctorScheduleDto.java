package com.mediintel.dto.schedule;

import com.mediintel.entity.DoctorSchedule;

import java.time.DayOfWeek;
import java.time.LocalTime;

public record DoctorScheduleDto(
        Long id,
        Long doctorId,
        String doctorCode,
        String doctorName,
        DayOfWeek dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        Integer slotDurationMinutes,
        Boolean isActive
) {
    public static DoctorScheduleDto from(DoctorSchedule s) {
        return new DoctorScheduleDto(
                s.getId(),
                s.getDoctor().getId(),
                s.getDoctor().getDoctorCode(),
                s.getDoctor().getUser().getFullName(),
                s.getDayOfWeek(),
                s.getStartTime(),
                s.getEndTime(),
                s.getSlotDurationMinutes(),
                s.getIsActive()
        );
    }
}
