package com.stackict.exams.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.stackict.exams.model.Role;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.security.JwtService;
import com.stackict.exams.web.dto.CreateStudentRequest;
import com.stackict.exams.web.dto.CreateTeacherRequest;
import com.stackict.exams.web.dto.LoginRequest;
import com.stackict.exams.web.dto.LoginResponse;
import com.stackict.exams.web.dto.UserDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    /** Exchange email + password for a token. Fully separate login from the LMS. */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        String email = req.email().trim().toLowerCase();
        User user = users.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return new LoginResponse(jwt.generate(user), toDto(user));
    }

    /** Who am I? Used by the frontend to restore a session on page load. */
    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal AuthUser user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not logged in");
        }
        return new UserDto(user.id(), user.name(), user.email(), user.role().name(), user.grade());
    }

    /** Teacher lists all accounts (students + teachers) for the People management page. */
    @GetMapping("/users")
    @PreAuthorize("hasRole('TEACHER')")
    public List<UserDto> listUsers() {
        return users.findAllByOrderByRoleAscFullNameAsc().stream().map(AuthController::toDto).toList();
    }

    /** Teacher creates a student account (mirrors how the LMS provisions students). */
    @PostMapping("/students")
    @PreAuthorize("hasRole('TEACHER')")
    public UserDto createStudent(@Valid @RequestBody CreateStudentRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with that email already exists");
        }
        User student = new User();
        student.setEmail(email);
        student.setFullName(req.fullName().trim());
        student.setPasswordHash(encoder.encode(req.password()));
        student.setRole(Role.STUDENT);
        student.setGrade(req.grade());
        users.save(student);
        return toDto(student);
    }

    /** Teacher creates another teacher account. Teachers have no grade. */
    @PostMapping("/teachers")
    @PreAuthorize("hasRole('TEACHER')")
    public UserDto createTeacher(@Valid @RequestBody CreateTeacherRequest req) {
        String email = req.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with that email already exists");
        }
        User teacher = new User();
        teacher.setEmail(email);
        teacher.setFullName(req.fullName().trim());
        teacher.setPasswordHash(encoder.encode(req.password()));
        teacher.setRole(Role.TEACHER);
        teacher.setGrade(null);
        users.save(teacher);
        return toDto(teacher);
    }

    private static UserDto toDto(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole().name(), u.getGrade());
    }
}
