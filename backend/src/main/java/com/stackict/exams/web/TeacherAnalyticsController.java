package com.stackict.exams.web;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import com.stackict.exams.model.Answer;
import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.AttemptStatus;
import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.Question;
import com.stackict.exams.model.Role;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.AnswerRepository;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.ExamPaperRepository;
import com.stackict.exams.repo.QuestionRepository;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.web.dto.StudentAnalysisDto;
import com.stackict.exams.web.dto.StudentAnalysisDto.PaperResultDto;
import com.stackict.exams.web.dto.TeacherOverviewDto;
import com.stackict.exams.web.dto.TeacherOverviewDto.PaperPerformanceDto;
import com.stackict.exams.web.dto.TeacherPaperAnalyticsDto;
import com.stackict.exams.web.dto.TeacherPaperAnalyticsDto.QuestionStatDto;
import com.stackict.exams.web.dto.TeacherPaperAnalyticsDto.RankingDto;

@RestController
@RequestMapping("/api/teacher")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherAnalyticsController {

    private static final List<AttemptStatus> FINISHED = List.of(AttemptStatus.SUBMITTED, AttemptStatus.AUTO_SUBMITTED);

    private final ExamPaperRepository papers;
    private final QuestionRepository questions;
    private final AttemptRepository attempts;
    private final AnswerRepository answers;
    private final UserRepository users;

    public TeacherAnalyticsController(ExamPaperRepository papers, QuestionRepository questions,
                                       AttemptRepository attempts, AnswerRepository answers, UserRepository users) {
        this.papers = papers;
        this.questions = questions;
        this.attempts = attempts;
        this.answers = answers;
        this.users = users;
    }

    @GetMapping("/papers/{id}/analytics")
    @Transactional(readOnly = true)
    public TeacherPaperAnalyticsDto paperAnalytics(@PathVariable Long id, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwnedPaper(id, me);
        List<Attempt> finished = attempts.findByPaperAndStatusIn(paper, FINISHED);

        if (finished.isEmpty()) {
            return new TeacherPaperAnalyticsDto(0, 0, 0, 0, List.of(), List.of());
        }

        double avg = finished.stream().mapToDouble(Attempt::getPercentage).average().orElse(0);
        double max = finished.stream().mapToDouble(Attempt::getPercentage).max().orElse(0);
        double min = finished.stream().mapToDouble(Attempt::getPercentage).min().orElse(0);

        List<Question> paperQuestions = questions.findByPaperOrderByOrderIndexAsc(paper);
        List<Answer> allAnswers = answers.findByAttemptIn(finished);
        Map<Long, List<Answer>> byQuestionId = allAnswers.stream()
                .collect(Collectors.groupingBy(a -> a.getQuestion().getId()));

        List<QuestionStatDto> questionStats = paperQuestions.stream().map(q -> {
            List<Answer> qAnswers = byQuestionId.getOrDefault(q.getId(), List.of());
            long answered = qAnswers.stream().filter(a -> a.getSelectedOption() != null).count();
            long correct = qAnswers.stream().filter(a -> a.getSelectedOption() == q.getCorrectOption()).count();
            double correctPercent = answered == 0 ? 0 : Math.round((correct * 1000.0) / answered) / 10.0;
            return new QuestionStatDto(q.getOrderIndex(), q.getQuestionText(), correctPercent, (int) answered);
        }).sorted(Comparator.comparingDouble(QuestionStatDto::correctPercent)).toList();

        List<RankingDto> ranking = finished.stream()
                .sorted(Comparator.comparingDouble(Attempt::getPercentage).reversed())
                .map(a -> new RankingDto(a.getStudent().getFullName(), a.getTotalMarks(), a.getMaxMarks(),
                        a.getPercentage(), a.getSubmittedAt()))
                .toList();

        return new TeacherPaperAnalyticsDto((int) finished.stream().count(), round1(avg), round1(max), round1(min),
                questionStats, ranking);
    }

    @GetMapping("/analytics/overview")
    @Transactional(readOnly = true)
    public TeacherOverviewDto overview(@AuthenticationPrincipal AuthUser me) {
        User teacher = users.findById(me.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        List<ExamPaper> myPapers = papers.findByCreatedBy(teacher);

        List<PaperPerformanceDto> performance = myPapers.stream().map(p -> {
            List<Attempt> finished = attempts.findByPaperAndStatusIn(p, FINISHED);
            double avg = finished.stream().mapToDouble(Attempt::getPercentage).average().orElse(0);
            return new PaperPerformanceDto(p.getId(), p.getTitle(), finished.size(), round1(avg));
        }).sorted(Comparator.comparing(PaperPerformanceDto::paperTitle)).toList();

        int totalAttempts = performance.stream().mapToInt(PaperPerformanceDto::attemptedCount).sum();
        double overallAvg = performance.stream()
                .filter(p -> p.attemptedCount() > 0)
                .mapToDouble(PaperPerformanceDto::averagePercentage)
                .average().orElse(0);
        long publishedCount = myPapers.stream().filter(p -> p.getStatus().name().equals("PUBLISHED")).count();

        return new TeacherOverviewDto(myPapers.size(), (int) publishedCount, totalAttempts, round1(overallAvg), performance);
    }

    /** All of one student's attempts, restricted to papers this teacher owns. Each entry is the
     *  student's current result on that paper (see StudentAnalysisDto for why "attempts" here
     *  means attempted-or-not rather than a retake count). */
    @GetMapping("/students/{studentId}/analysis")
    @Transactional(readOnly = true)
    public StudentAnalysisDto studentAnalysis(@PathVariable Long studentId, @AuthenticationPrincipal AuthUser me) {
        User student = users.findById(studentId)
                .filter(u -> u.getRole() == Role.STUDENT)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));

        List<PaperResultDto> paperResults = attempts.findByStudent(student).stream()
                .filter(a -> a.getPaper().getCreatedBy().getId().equals(me.id()))
                .sorted(Comparator.comparing(a -> a.getPaper().getTitle()))
                .map(a -> new PaperResultDto(a.getPaper().getId(), a.getPaper().getTitle(), a.getPaper().getSubject(),
                        a.getPaper().getUnit(), a.getStatus().name(), a.getTotalMarks(), a.getMaxMarks(),
                        a.getPercentage(), a.getGrade(), a.getPassed(), a.getSubmittedAt()))
                .toList();

        double avg = paperResults.stream().filter(p -> p.percentage() != null)
                .mapToDouble(PaperResultDto::percentage).average().orElse(0);
        double max = paperResults.stream().filter(p -> p.percentage() != null)
                .mapToDouble(PaperResultDto::percentage).max().orElse(0);

        return new StudentAnalysisDto(student.getId(), student.getFullName(), student.getEmail(), student.getGrade(),
                paperResults.size(), round1(avg), round1(max), paperResults);
    }

    private ExamPaper loadOwnedPaper(Long id, AuthUser me) {
        ExamPaper paper = papers.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper not found"));
        if (!paper.getCreatedBy().getId().equals(me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your paper");
        }
        return paper;
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
