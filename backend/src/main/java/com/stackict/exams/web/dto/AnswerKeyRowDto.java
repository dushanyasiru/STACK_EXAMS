package com.stackict.exams.web.dto;

/** One row from the answer-key CSV, matched to a parsed question by orderIndex. */
public record AnswerKeyRowDto(
        int orderIndex,
        String correctOption,
        Integer marks,
        String explanation) {
}
