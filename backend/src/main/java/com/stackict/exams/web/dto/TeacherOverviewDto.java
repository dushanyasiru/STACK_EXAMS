package com.stackict.exams.web.dto;

import java.util.List;

public record TeacherOverviewDto(
        int totalPapers,
        int publishedPapers,
        int totalAttempts,
        double averagePercentage,
        List<PaperPerformanceDto> paperPerformance) {

    public record PaperPerformanceDto(Long paperId, String paperTitle, int attemptedCount, double averagePercentage) {
    }
}
