package com.stackict.exams.web.dto;

/** A question as seen by the student DURING an attempt - no correctOption, no explanation. */
public record AttemptQuestionDto(
        Long questionId,
        Integer orderIndex,
        String questionText,
        String questionImage,
        String questionTable,
        String optionA,
        String optionB,
        String optionC,
        String optionD,
        Integer marks,
        String selectedOption,
        boolean flagged) {
}
