package com.stackict.exams.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Teacher creates another teacher account. Teachers have no grade. */
public record CreateTeacherRequest(
        @NotBlank @Email String email,
        @NotBlank String fullName,
        @NotBlank String password) {
}
