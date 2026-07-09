package com.stackict.exams.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateStudentRequest(
        @NotBlank @Email String email,
        @NotBlank String fullName,
        @NotBlank String password,
        @NotNull Integer grade) {
}
