package com.stackict.exams.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Used for both create and update. numQuestions is NOT here - it's derived
 *  from the actual imported/added questions, not typed in by the teacher,
 *  so the count shown to students always matches reality. */
public record SavePaperRequest(
        @NotBlank String title,
        String description,
        @NotNull @Min(10) @Max(11) Integer grade,
        @NotBlank String subject,
        String unit,
        @NotNull @Min(1) Integer durationMinutes,
        @NotNull @Min(0) @Max(100) Integer passingMarkPercent,
        boolean showExplanations) {
}
