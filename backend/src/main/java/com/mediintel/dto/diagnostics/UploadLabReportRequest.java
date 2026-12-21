package com.mediintel.dto.diagnostics;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UploadLabReportRequest(
        @NotBlank(message = "Report title is required")
        @Size(max = 150)
        String reportTitle,

        @NotBlank(message = "Result summary is required")
        @Size(max = 4000)
        String resultSummary,

        @Size(max = 4000)
        String findings,

        @Size(max = 255)
        String referenceRange,

        Boolean isAbnormal,

        @Size(max = 500)
        String filePath
) {
}
