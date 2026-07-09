package com.stackict.exams.web.dto;

import java.time.Instant;
import java.util.List;

public record AttemptDetailDto(
        Long id,
        Long paperId,
        String paperTitle,
        Integer durationMinutes,
        Integer passingMarkPercent,
        String status,
        Instant startedAt,
        Instant deadlineAt,
        List<AttemptQuestionDto> questions) {
}
