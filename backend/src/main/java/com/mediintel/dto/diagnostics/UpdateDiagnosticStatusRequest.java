package com.mediintel.dto.diagnostics;

import com.mediintel.entity.DiagnosticStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateDiagnosticStatusRequest(
        @NotNull(message = "Diagnostic status is required")
        DiagnosticStatus status
) {
}
