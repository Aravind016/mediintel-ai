package com.mediintel.dto.department;

import com.mediintel.entity.Department;

import java.time.Instant;

public record DepartmentDto(
        Long id,
        String name,
        String code,
        String description,
        Boolean isActive,
        Instant createdAt,
        Instant updatedAt
) {
    public static DepartmentDto from(Department d) {
        return new DepartmentDto(
                d.getId(),
                d.getName(),
                d.getCode(),
                d.getDescription(),
                d.getIsActive(),
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }
}
