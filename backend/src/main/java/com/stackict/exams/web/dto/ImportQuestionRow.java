package com.stackict.exams.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;

/** The finalized, merged (docx + answer key) row the teacher confirms on import. */
public record ImportQuestionRow(
        @NotNull @Min(1) Integer orderIndex,
        @NotBlank String questionText,
        String questionImage,
        String questionTable,
        @NotBlank String optionA,
        @NotBlank String optionB,
        @NotBlank String optionC,
        @NotBlank String optionD,
        @NotNull String correctOption,
        String explanation,
        Integer marks) {
}
