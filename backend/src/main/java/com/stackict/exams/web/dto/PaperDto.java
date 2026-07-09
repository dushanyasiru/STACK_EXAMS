package com.stackict.exams.web.dto;

import java.time.Instant;

public record PaperDto(
        Long id,
        String title,
        String description,
        Integer grade,
        String subject,
        String unit,
        Integer durationMinutes,
        Integer numQuestions,
        Integer passingMarkPercent,
        boolean showExplanations,
        String status,
        Instant createdAt) {
}
