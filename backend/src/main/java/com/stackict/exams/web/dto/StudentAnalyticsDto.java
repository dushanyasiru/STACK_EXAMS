package com.stackict.exams.web.dto;

import java.util.List;

public record StudentAnalyticsDto(
        int totalAttempts,
        double averagePercentage,
        double highestPercentage,
        double lowestPercentage,
        List<GroupStatDto> byUnit,
        List<GroupStatDto> bySubject,
        List<TrendPointDto> trend,
        List<GroupStatDto> monthlyImprovement) {

    public record GroupStatDto(String label, double avgPercentage, int count) {
    }

    public record TrendPointDto(String date, String paperTitle, double percentage) {
    }
}
