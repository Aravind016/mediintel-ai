package com.mediintel.dto.bed;

import com.mediintel.entity.Bed;
import com.mediintel.entity.BedStatus;
import com.mediintel.entity.WardType;

public record BedDto(
        Long id,
        Long wardId,
        String wardName,
        WardType wardType,
        String bedNumber,
        BedStatus status,
        String notes
) {
    public static BedDto from(Bed bed) {
        return new BedDto(
                bed.getId(),
                bed.getWard().getId(),
                bed.getWard().getName(),
                bed.getWard().getWardType(),
                bed.getBedNumber(),
                bed.getStatus(),
                bed.getNotes()
        );
    }
}
