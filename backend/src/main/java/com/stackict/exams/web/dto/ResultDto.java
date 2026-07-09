package com.stackict.exams.web.dto;

import java.time.Instant;
import java.util.List;

public record ResultDto(
        Long attemptId,
        Long paperId,
        String paperTitle,
        Integer correctCount,
        Integer wrongCount,
        Integer skippedCount,
        Integer totalMarks,
        Integer maxMarks,
        Double percentage,
        String grade,
        Boolean passed,
        Integer passingMarkPercent,
        Long timeTakenSeconds,
        Instant submittedAt,
        boolean showExplanations,
        List<ResultQuestionDto> questions) {
}
