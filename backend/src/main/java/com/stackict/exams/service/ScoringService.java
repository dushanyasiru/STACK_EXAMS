package com.stackict.exams.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.stereotype.Service;

import com.stackict.exams.model.Answer;
import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.AttemptStatus;
import com.stackict.exams.model.Question;
import com.stackict.exams.repo.AnswerRepository;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.QuestionRepository;

/**
 * Compares a student's answers against the answer key and writes the score onto the
 * Attempt. Shared by the explicit "Submit" action and the lazy-expiry check (any GET
 * on an attempt past its deadline gets auto-scored right there - no cron job needed).
 */
@Service
public class ScoringService {

    private final QuestionRepository questions;
    private final AnswerRepository answers;
    private final AttemptRepository attempts;

    public ScoringService(QuestionRepository questions, AnswerRepository answers, AttemptRepository attempts) {
        this.questions = questions;
        this.answers = answers;
        this.attempts = attempts;
    }

    public Attempt score(Attempt attempt, Instant finishTime, AttemptStatus finalStatus) {
        List<Question> paperQuestions = questions.findByPaperOrderByOrderIndexAsc(attempt.getPaper());
        Map<Long, Answer> answersByQuestionId = answers.findByAttempt(attempt).stream()
                .collect(java.util.stream.Collectors.toMap(a -> a.getQuestion().getId(), Function.identity()));

        int correct = 0, wrong = 0, skipped = 0, totalMarks = 0, maxMarks = 0;
        for (Question q : paperQuestions) {
            maxMarks += q.getMarks();
            Answer a = answersByQuestionId.get(q.getId());
            if (a == null || a.getSelectedOption() == null) {
                skipped++;
            } else if (a.getSelectedOption() == q.getCorrectOption()) {
                correct++;
                totalMarks += q.getMarks();
            } else {
                wrong++;
            }
        }

        double percentage = maxMarks == 0 ? 0.0 : Math.round((totalMarks * 1000.0) / maxMarks) / 10.0;
        boolean passed = percentage >= attempt.getPaper().getPassingMarkPercent();
        long timeTakenSeconds = Duration.between(attempt.getStartedAt(), finishTime).getSeconds();

        attempt.setCorrectCount(correct);
        attempt.setWrongCount(wrong);
        attempt.setSkippedCount(skipped);
        attempt.setTotalMarks(totalMarks);
        attempt.setMaxMarks(maxMarks);
        attempt.setPercentage(percentage);
        attempt.setGrade(gradeFor(percentage));
        attempt.setPassed(passed);
        attempt.setTimeTakenSeconds(Math.max(0, timeTakenSeconds));
        attempt.setSubmittedAt(finishTime);
        attempt.setStatus(finalStatus);

        return attempts.save(attempt);
    }

    /** Sri Lankan O/L-style grade bands, distinct from the paper's own passingMarkPercent. */
    private static String gradeFor(double percentage) {
        if (percentage >= 75) return "A";
        if (percentage >= 65) return "B";
        if (percentage >= 55) return "C";
        if (percentage >= 35) return "S";
        return "W";
    }
}
