package com.mediintel.dto.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mediintel.entity.Role;
import com.mediintel.entity.UserStatus;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserSummaryDto(
        Long id,
        String fullName,
        String email,
        String phone,
        Role role,
        UserStatus status,
        String patientCode
) {
}
