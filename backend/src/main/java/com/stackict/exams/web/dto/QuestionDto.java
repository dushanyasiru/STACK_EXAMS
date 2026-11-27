package com.stackict.exams.web.dto;

public record QuestionDto(
        Long id,
        Integer orderIndex,
        String questionText,
        String questionImage,
        String questionTable,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        String correctOption,
        String explanation,
        Integer marks) {
}
