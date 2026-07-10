package com.stackict.exams.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Password is optional here — blank means "keep the current password". */
public record UpdateTeacherRequest(
        @NotBlank @Email String email,
        @NotBlank String fullName,
        String password) {
}
