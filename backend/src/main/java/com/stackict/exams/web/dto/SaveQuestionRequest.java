package com.stackict.exams.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SaveQuestionRequest(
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
