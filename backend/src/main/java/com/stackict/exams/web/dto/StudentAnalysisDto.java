package com.stackict.exams.web.dto;

import java.time.Instant;
import java.util.List;

/** Per-student breakdown of attempts across all of the requesting teacher's papers.
 *  Note: the Attempt table keeps one row per (paper, student) - a restart resets that
 *  row in place rather than creating history (see Attempt.java), so each paper here
 *  reflects the student's current/latest attempt, not a count of retakes. */
public record StudentAnalysisDto(
        Long studentId,
        String studentName,
        String email,
        Integer grade,
        int papersAttempted,
        double averagePercentage,
        double highestPercentage,
        List<PaperResultDto> papers) {

    public record PaperResultDto(
            Long paperId,
            String paperTitle,
            String subject,
            String unit,
            String status,
            Integer totalMarks,
            Integer maxMarks,
            Double percentage,
            String grade,
            Boolean passed,
            Instant submittedAt) {
    }
}
