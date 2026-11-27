package com.stackict.exams.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.Role;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.AnswerRepository;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.ExamPaperRepository;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.security.JwtService;
import com.stackict.exams.web.dto.CreateStudentRequest;
import com.stackict.exams.web.dto.CreateTeacherRequest;
import com.stackict.exams.web.dto.LoginRequest;
import com.stackict.exams.web.dto.LoginResponse;
import com.stackict.exams.web.dto.UpdateStudentRequest;
import com.stackict.exams.web.dto.UpdateTeacherRequest;
import com.stackict.exams.web.dto.UserDto;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ExamPaperRepository papers;
    private final AttemptRepository attempts;
    private final AnswerRepository answers;
    private final com.stackict.exams.security.LmsSsoService sso;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt,
                           ExamPaperRepository papers, AttemptRepository attempts, AnswerRepository answers,
                           com.stackict.exams.security.LmsSsoService sso) {
        this.sso = sso;
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.papers = papers;
        this.attempts = attempts;
        this.answers = answers;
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

    /**
     * Single sign-on from the LMS "Exams" button. The LMS vouches for the student with a signed,
     * 60-second, one-use pass; we sign them in, creating the student account on first visit.
     * Teacher accounts can never be reached this way.
     */
    @PostMapping("/sso")
    @Transactional
    public LoginResponse sso(@Valid @RequestBody com.stackict.exams.web.dto.SsoRequest req) {
        var id = sso.verify(req.token());
        User user = users.findByEmail(id.email()).orElse(null);
        if (user != null && user.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Teacher accounts sign in with their password");
        }
        if (user == null) {
            user = new User();
            user.setEmail(id.email());
            user.setRole(Role.STUDENT);
            // No usable password: this student enters through the LMS button (a teacher can set one on the People page).
            user.setPasswordHash(encoder.encode(java.util.UUID.randomUUID().toString()));
        }
        if (id.name() != null && !id.name().isBlank()) user.setFullName(id.name().trim());
        else if (user.getFullName() == null) user.setFullName(id.email());
        if (id.grade() != null) user.setGrade(id.grade());
        users.save(user);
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

    /** Teacher edits a student's details. Password is only changed if a new one is provided. */
    @PutMapping("/students/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    public UserDto updateStudent(@PathVariable Long id, @Valid @RequestBody UpdateStudentRequest req) {
        User student = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
        if (student.getRole() != Role.STUDENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a student account");
        }
        applyEmail(student, req.email());
        student.setFullName(req.fullName().trim());
        student.setGrade(req.grade());
        if (req.password() != null && !req.password().isBlank()) {
            student.setPasswordHash(encoder.encode(req.password()));
        }
        users.save(student);
        return toDto(student);
    }

    /** Teacher edits another teacher's details. Password is only changed if a new one is provided. */
    @PutMapping("/teachers/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    public UserDto updateTeacher(@PathVariable Long id, @Valid @RequestBody UpdateTeacherRequest req) {
        User teacher = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher not found"));
        if (teacher.getRole() != Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a teacher account");
        }
        applyEmail(teacher, req.email());
        teacher.setFullName(req.fullName().trim());
        if (req.password() != null && !req.password().isBlank()) {
            teacher.setPasswordHash(encoder.encode(req.password()));
        }
        users.save(teacher);
        return toDto(teacher);
    }

    /** Teacher removes a student or teacher account. Deleting a student also deletes their exam
     *  attempts/answers (their results go with them). Deleting a teacher who has authored exam
     *  papers is still blocked — papers are shared, multi-student data, not the teacher's alone
     *  to take with them. */
    @DeleteMapping("/users/{id}")
    @PreAuthorize("hasRole('TEACHER')")
    @Transactional
    public void deleteUser(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        User target = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (target.getId().equals(me.id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't delete your own account");
        }
        if (target.getRole() == Role.STUDENT) {
            List<Attempt> studentAttempts = attempts.findByStudent(target);
            answers.deleteByAttemptIn(studentAttempts);
            attempts.deleteAll(studentAttempts);
        }
        if (target.getRole() == Role.TEACHER && papers.existsByCreatedBy(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This teacher has created exam papers, so their account can't be deleted. Delete their papers first.");
        }
        users.delete(target);
    }

    /** Shared by update endpoints: normalizes the email and rejects it if another account already has it. */
    private void applyEmail(User user, String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        if (!email.equals(user.getEmail()) && users.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with that email already exists");
        }
        user.setEmail(email);
    }

    private static UserDto toDto(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole().name(), u.getGrade());
    }
}
