package com.stackict.exams.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Password is optional here — blank means "keep the current password". */
public record UpdateStudentRequest(
        @NotBlank @Email String email,
        @NotBlank String fullName,
        String password,
        @NotNull Integer grade) {
}
