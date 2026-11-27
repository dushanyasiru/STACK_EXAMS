package com.stackict.exams.web;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.stackict.exams.model.Answer;
import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.AttemptStatus;
import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.Option;
import com.stackict.exams.model.PaperStatus;
import com.stackict.exams.model.Question;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.AnswerRepository;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.ExamPaperRepository;
import com.stackict.exams.repo.QuestionRepository;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.service.ScoringService;
import com.stackict.exams.web.dto.AttemptDetailDto;
import com.stackict.exams.web.dto.AttemptQuestionDto;
import com.stackict.exams.web.dto.ResultDto;
import com.stackict.exams.web.dto.SaveAnswerRequest;

@RestController
@PreAuthorize("hasRole('STUDENT')")
public class AttemptController {

    private final ExamPaperRepository papers;
    private final QuestionRepository questions;
    private final AttemptRepository attempts;
    private final AnswerRepository answers;
    private final UserRepository users;
    private final ScoringService scoring;

    public AttemptController(ExamPaperRepository papers, QuestionRepository questions, AttemptRepository attempts,
                              AnswerRepository answers, UserRepository users, ScoringService scoring) {
        this.papers = papers;
        this.questions = questions;
        this.attempts = attempts;
        this.answers = answers;
        this.users = users;
        this.scoring = scoring;
    }

    @PostMapping("/api/student/papers/{paperId}/attempts")
    @Transactional
    public AttemptDetailDto start(@PathVariable Long paperId, @AuthenticationPrincipal AuthUser me) {
        User student = requireUser(me);
        ExamPaper paper = papers.findById(paperId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper not found"));
        if (paper.getStatus() != PaperStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This paper is not available to you");
        }
        Instant now = Instant.now();
        Attempt attempt = attempts.findByPaperAndStudent(paper, student).orElseGet(() -> {
            Attempt a = new Attempt();
            a.setPaper(paper);
            a.setStudent(student);
            return a;
        });
        boolean isExisting = attempt.getId() != null;
        if (isExisting && attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have an attempt in progress for this paper");
        }
        // Restarting an already-finished attempt reuses this same row rather than creating a
        // second one (the (paper_id, student_id) column pair is still unique in the database) -
        // so the student's previous score/answers on this paper are wiped, not kept as history.
        if (isExisting) {
            answers.deleteByAttemptIn(List.of(attempt));
        }
        attempt.setStartedAt(now);
        attempt.setDeadlineAt(now.plus(paper.getDurationMinutes(), ChronoUnit.MINUTES));
        attempt.setStatus(AttemptStatus.IN_PROGRESS);
        attempt.setSubmittedAt(null);
        attempt.setCorrectCount(null);
        attempt.setWrongCount(null);
        attempt.setSkippedCount(null);
        attempt.setTotalMarks(null);
        attempt.setMaxMarks(null);
        attempt.setPercentage(null);
        attempt.setGrade(null);
        attempt.setPassed(null);
        attempt.setTimeTakenSeconds(null);
        attempts.save(attempt);

        return toDetail(attempt);
    }

    @GetMapping("/api/student/attempts/{id}")
    @Transactional
    public AttemptDetailDto get(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        Attempt attempt = loadOwned(id, me);
        applyLazyExpiryIfNeeded(attempt);
        return toDetail(attempt);
    }

    @PutMapping("/api/student/attempts/{id}/answers/{questionId}")
    @Transactional
    public void saveAnswer(@PathVariable Long id, @PathVariable Long questionId,
                            @RequestBody SaveAnswerRequest req, @AuthenticationPrincipal AuthUser me) {
        Attempt attempt = loadOwned(id, me);
        applyLazyExpiryIfNeeded(attempt);
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This attempt is no longer in progress");
        }
        Question question = questions.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
        if (!question.getPaper().getId().equals(attempt.getPaper().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Question does not belong to this paper");
        }

        Answer answer = answers.findByAttemptAndQuestion(attempt, question).orElseGet(() -> {
            Answer a = new Answer();
            a.setAttempt(attempt);
            a.setQuestion(question);
            return a;
        });
        answer.setSelectedOption(req.selectedOption() == null || req.selectedOption().isBlank()
                ? null : Option.valueOf(req.selectedOption().toUpperCase()));
        answer.setFlagged(req.flagged());
        answer.setUpdatedAt(Instant.now());
        answers.save(answer);
    }

    @PostMapping("/api/student/attempts/{id}/submit")
    @Transactional
    public ResultDto submit(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        Attempt attempt = loadOwned(id, me);
        applyLazyExpiryIfNeeded(attempt);
        if (attempt.getStatus() != AttemptStatus.IN_PROGRESS) {
            if (attempt.getStatus() == AttemptStatus.AUTO_SUBMITTED || attempt.getStatus() == AttemptStatus.SUBMITTED) {
                return toResult(attempt); // already finalized (e.g. by lazy expiry) - just return it
            }
        }
        scoring.score(attempt, Instant.now(), AttemptStatus.SUBMITTED);
        return toResult(attempt);
    }

    @GetMapping("/api/student/attempts/{id}/result")
    @Transactional
    public ResultDto result(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        Attempt attempt = loadOwned(id, me);
        applyLazyExpiryIfNeeded(attempt);
        if (attempt.getStatus() == AttemptStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This attempt hasn't been submitted yet");
        }
        return toResult(attempt);
    }

    private void applyLazyExpiryIfNeeded(Attempt attempt) {
        if (attempt.getStatus() == AttemptStatus.IN_PROGRESS && Instant.now().isAfter(attempt.getDeadlineAt())) {
            scoring.score(attempt, attempt.getDeadlineAt(), AttemptStatus.AUTO_SUBMITTED);
        }
    }

    private Attempt loadOwned(Long id, AuthUser me) {
        Attempt attempt = attempts.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Attempt not found"));
        if (!attempt.getStudent().getId().equals(me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your attempt");
        }
        return attempt;
    }

    private User requireUser(AuthUser me) {
        return users.findById(me.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private AttemptDetailDto toDetail(Attempt attempt) {
        List<Question> paperQuestions = questions.findByPaperOrderByOrderIndexAsc(attempt.getPaper());
        Map<Long, Answer> byQuestionId = answers.findByAttempt(attempt).stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.getQuestion().getId(), Function.identity()));

        List<AttemptQuestionDto> questionDtos = paperQuestions.stream().map(q -> {
            Answer a = byQuestionId.get(q.getId());
            return new AttemptQuestionDto(q.getId(), q.getOrderIndex(), q.getQuestionText(),
                    q.getQuestionImage(), q.getQuestionTable(), q.getOptionA(),
                    q.getOptionB(), q.getOptionC(), q.getOptionD(), q.getMarks(),
                    a != null && a.getSelectedOption() != null ? a.getSelectedOption().name() : null,
                    a != null && a.isFlagged());
        }).toList();

        return new AttemptDetailDto(attempt.getId(), attempt.getPaper().getId(), attempt.getPaper().getTitle(),
                attempt.getPaper().getDurationMinutes(), attempt.getPaper().getPassingMarkPercent(),
                attempt.getStatus().name(), attempt.getStartedAt(), attempt.getDeadlineAt(), questionDtos);
    }

    private ResultDto toResult(Attempt attempt) {
        List<Question> paperQuestions = questions.findByPaperOrderByOrderIndexAsc(attempt.getPaper());
        Map<Long, Answer> byQuestionId = answers.findByAttempt(attempt).stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.getQuestion().getId(), Function.identity()));
        boolean showExplanations = attempt.getPaper().isShowExplanations();

        List<com.stackict.exams.web.dto.ResultQuestionDto> questionDtos = paperQuestions.stream().map(q -> {
            Answer a = byQuestionId.get(q.getId());
            Option selected = a != null ? a.getSelectedOption() : null;
            Boolean correct = selected == null ? null : selected == q.getCorrectOption();
            return new com.stackict.exams.web.dto.ResultQuestionDto(q.getOrderIndex(), q.getQuestionText(),
                    q.getQuestionImage(), q.getQuestionTable(),
                    q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD(), q.getCorrectOption().name(),
                    selected != null ? selected.name() : null, correct,
                    showExplanations ? q.getExplanation() : null, q.getMarks());
        }).toList();

        return new ResultDto(attempt.getId(), attempt.getPaper().getId(), attempt.getPaper().getTitle(),
                attempt.getCorrectCount(), attempt.getWrongCount(), attempt.getSkippedCount(), attempt.getTotalMarks(),
                attempt.getMaxMarks(), attempt.getPercentage(), attempt.getGrade(), attempt.getPassed(),
                attempt.getPaper().getPassingMarkPercent(), attempt.getTimeTakenSeconds(), attempt.getSubmittedAt(),
                showExplanations, questionDtos);
    }
}
