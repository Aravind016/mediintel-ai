package com.mediintel.dto.schedule;

import com.mediintel.entity.DoctorLeave;
import com.mediintel.entity.LeaveStatus;

import java.time.LocalDate;

public record DoctorLeaveDto(
        Long id,
        Long doctorId,
        String doctorName,
        LocalDate leaveDate,
        String reason,
        LeaveStatus status
) {
    public static DoctorLeaveDto from(DoctorLeave leave) {
        return new DoctorLeaveDto(
                leave.getId(),
                leave.getDoctor().getId(),
                leave.getDoctor().getUser().getFullName(),
                leave.getLeaveDate(),
                leave.getReason(),
                leave.getStatus()
        );
    }
}
