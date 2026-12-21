package com.mediintel.dto.bed;

import com.mediintel.entity.WardType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateWardRequest(
        Long departmentId,

        @NotBlank(message = "Ward name is required")
        @Size(min = 2, max = 80)
        String name,

        @NotNull(message = "Ward type is required")
        WardType wardType,

        Integer floorNumber,

        @NotNull(message = "Total capacity is required")
        @Min(1)
        Integer totalCapacity,

        @DecimalMin("0.0")
        BigDecimal dailyRate,

        @Size(max = 300)
        String description
) {
}
