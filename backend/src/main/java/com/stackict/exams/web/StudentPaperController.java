package com.stackict.exams.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.PaperStatus;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.ExamPaperRepository;
import com.stackict.exams.repo.QuestionRepository;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.web.dto.StudentPaperDto;

@RestController
@RequestMapping("/api/student/papers")
@PreAuthorize("hasRole('STUDENT')")
public class StudentPaperController {

    private final ExamPaperRepository papers;
    private final AttemptRepository attempts;
    private final UserRepository users;
    private final QuestionRepository questions;

    public StudentPaperController(ExamPaperRepository papers, AttemptRepository attempts, UserRepository users,
                                   QuestionRepository questions) {
        this.papers = papers;
        this.attempts = attempts;
        this.users = users;
        this.questions = questions;
    }

    @GetMapping
    public List<StudentPaperDto> list(@AuthenticationPrincipal AuthUser me) {
        User student = users.findById(me.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        List<ExamPaper> published = papers.findByStatusAndGrade(PaperStatus.PUBLISHED, student.getGrade());

        return published.stream().map(p -> {
            Attempt existing = attempts.findByPaperAndStudent(p, student).orElse(null);
            int questionCount = (int) questions.countByPaper(p);
            return new StudentPaperDto(p.getId(), p.getTitle(), p.getDescription(), p.getGrade(), p.getSubject(),
                    p.getUnit(), p.getDurationMinutes(), questionCount, p.getPassingMarkPercent(),
                    existing != null ? existing.getStatus().name() : null,
                    existing != null ? existing.getId() : null);
        }).toList();
    }
}
