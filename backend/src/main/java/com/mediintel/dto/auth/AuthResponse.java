package com.mediintel.dto.auth;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserSummaryDto user
) {
}
