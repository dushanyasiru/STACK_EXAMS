package com.stackict.exams.web;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.PaperStatus;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.AnswerRepository;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.ExamPaperRepository;
import com.stackict.exams.repo.QuestionRepository;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.web.dto.PaperDto;
import com.stackict.exams.web.dto.SavePaperRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/teacher/papers")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherPaperController {

    private static final int MAX_QUESTIONS = 40;

    private final ExamPaperRepository papers;
    private final QuestionRepository questions;
    private final UserRepository users;
    private final AttemptRepository attempts;
    private final AnswerRepository answers;

    public TeacherPaperController(ExamPaperRepository papers, QuestionRepository questions, UserRepository users,
                                   AttemptRepository attempts, AnswerRepository answers) {
        this.papers = papers;
        this.questions = questions;
        this.users = users;
        this.attempts = attempts;
        this.answers = answers;
    }

    @GetMapping
    public List<PaperDto> list(@AuthenticationPrincipal AuthUser me) {
        User teacher = requireUser(me);
        List<ExamPaper> mine = papers.findByCreatedBy(teacher);
        if (mine.isEmpty()) return List.of();

        // One batched query for all question counts instead of one query per paper.
        Map<Long, Long> counts = questions.countGroupedByPaper(mine).stream()
                .collect(Collectors.toMap(row -> (Long) row[0], row -> (Long) row[1]));
        return mine.stream().map(p -> toDto(p, counts.getOrDefault(p.getId(), 0L))).toList();
    }

    @GetMapping("/{id}")
    public PaperDto get(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        return toDto(loadOwned(id, me));
    }

    @PostMapping
    public PaperDto create(@Valid @RequestBody SavePaperRequest req, @AuthenticationPrincipal AuthUser me) {
        User teacher = requireUser(me);
        ExamPaper paper = new ExamPaper();
        applyFields(paper, req);
        paper.setCreatedBy(teacher);
        paper.setStatus(PaperStatus.DRAFT);
        papers.save(paper);
        return toDto(paper);
    }

    @PutMapping("/{id}")
    public PaperDto update(@PathVariable Long id, @Valid @RequestBody SavePaperRequest req,
                            @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwned(id, me);
        applyFields(paper, req);
        papers.save(paper);
        return toDto(paper);
    }

    /** Deleting a paper also deletes any attempts/answers students have recorded against it —
     *  their results go with the paper. Answers reference both attempt and question, so they
     *  must be cleared before either of those. */
    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwned(id, me);
        List<Attempt> paperAttempts = attempts.findByPaper(paper);
        answers.deleteByAttemptIn(paperAttempts);
        attempts.deleteAll(paperAttempts);
        questions.deleteByPaper(paper);
        papers.delete(paper);
    }

    @PostMapping("/{id}/publish")
    public PaperDto publish(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwned(id, me);
        long count = questions.countByPaper(paper);
        if (count == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Add at least one question before publishing");
        }
        if (count > MAX_QUESTIONS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A paper can have at most " + MAX_QUESTIONS + " questions");
        }
        paper.setStatus(PaperStatus.PUBLISHED);
        papers.save(paper);
        return toDto(paper);
    }

    @PostMapping("/{id}/unpublish")
    public PaperDto unpublish(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwned(id, me);
        paper.setStatus(PaperStatus.DRAFT);
        papers.save(paper);
        return toDto(paper);
    }

    private static void applyFields(ExamPaper paper, SavePaperRequest req) {
        paper.setTitle(req.title().trim());
        paper.setDescription(req.description());
        paper.setGrade(req.grade());
        paper.setSubject(req.subject().trim());
        paper.setUnit(req.unit());
        paper.setDurationMinutes(req.durationMinutes());
        paper.setPassingMarkPercent(req.passingMarkPercent());
        paper.setShowExplanations(req.showExplanations());
    }

    private ExamPaper loadOwned(Long id, AuthUser me) {
        ExamPaper paper = papers.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper not found"));
        if (!paper.getCreatedBy().getId().equals(me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your paper");
        }
        return paper;
    }

    private User requireUser(AuthUser me) {
        return users.findById(me.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private PaperDto toDto(ExamPaper p) {
        return toDto(p, questions.countByPaper(p));
    }

    private PaperDto toDto(ExamPaper p, long actualCount) {
        return new PaperDto(p.getId(), p.getTitle(), p.getDescription(), p.getGrade(), p.getSubject(), p.getUnit(),
                p.getDurationMinutes(), (int) actualCount, p.getPassingMarkPercent(), p.isShowExplanations(),
                p.getStatus().name(), p.getCreatedAt());
    }
}
