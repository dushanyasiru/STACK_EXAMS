package com.stackict.exams.web.dto;

public record ResultQuestionDto(
        Integer orderIndex,
        String questionText,
        String questionImage,
        String questionTable,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        String correctOption,
        String selectedOption,
        Boolean correct,
        String explanation,
        Integer marks) {
}
