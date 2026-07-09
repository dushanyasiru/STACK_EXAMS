package com.stackict.exams.web.dto;

import java.time.Instant;
import java.util.List;

public record TeacherPaperAnalyticsDto(
        int attemptedCount,
        double averagePercentage,
        double highestPercentage,
        double lowestPercentage,
        List<QuestionStatDto> questionStats,
        List<RankingDto> ranking) {

    public record QuestionStatDto(int orderIndex, String questionText, double correctPercent, int timesAnswered) {
    }

    public record RankingDto(String studentName, Integer totalMarks, Integer maxMarks, double percentage, Instant submittedAt) {
    }
}
