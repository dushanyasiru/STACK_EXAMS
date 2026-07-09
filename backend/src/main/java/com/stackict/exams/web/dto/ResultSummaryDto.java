package com.stackict.exams.web.dto;

import java.time.Instant;

/** One row in the student's result history table. */
public record ResultSummaryDto(
        Long attemptId,
        Long paperId,
        String paperTitle,
        String subject,
        String unit,
        Integer totalMarks,
        Integer maxMarks,
        Double percentage,
        String grade,
        Boolean passed,
        Instant submittedAt) {
}
