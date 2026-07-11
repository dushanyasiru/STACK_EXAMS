package com.stackict.exams.web.dto;

public record StudentPaperDto(
        Long id,
        String title,
        String description,
        Integer grade,
        String subject,
        String unit,
        Integer durationMinutes,
        Integer numQuestions,
        Integer passingMarkPercent,
        String myAttemptStatus,
        Long myAttemptId,
        boolean myCanRetake) {
}
