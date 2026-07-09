package com.stackict.exams.web.dto;

public record UserDto(Long id, String fullName, String email, String role, Integer grade) {
}
