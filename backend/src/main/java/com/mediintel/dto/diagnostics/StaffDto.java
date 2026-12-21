package com.mediintel.dto.diagnostics;

import com.mediintel.entity.Staff;
import com.mediintel.entity.StaffType;
import com.mediintel.entity.WorkShift;

public record StaffDto(
        Long id,
        Long userId,
        String staffCode,
        String fullName,
        String email,
        StaffType staffType,
        WorkShift shift,
        Long departmentId,
        String departmentName
) {
    public static StaffDto from(Staff s) {
        return new StaffDto(
                s.getId(),
                s.getUser().getId(),
                s.getStaffCode(),
                s.getUser().getFullName(),
                s.getUser().getEmail(),
                s.getStaffType(),
                s.getShift(),
                s.getDepartment() != null ? s.getDepartment().getId() : null,
                s.getDepartment() != null ? s.getDepartment().getName() : null
        );
    }
}
