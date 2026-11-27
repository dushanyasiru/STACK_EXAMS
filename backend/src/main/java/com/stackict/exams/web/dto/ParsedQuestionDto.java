package com.stackict.exams.web.dto;

/** One question extracted from an uploaded .docx, before an answer key is applied. */
public record ParsedQuestionDto(
        int orderIndex,
        String questionText,
        String questionImage,
        String questionTable,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        boolean complete) {
}
