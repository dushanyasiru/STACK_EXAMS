package com.stackict.exams.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.stackict.exams.model.Answer;
import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.Question;

public interface AnswerRepository extends JpaRepository<Answer, Long> {
    Optional<Answer> findByAttemptAndQuestion(Attempt attempt, Question question);
    List<Answer> findByAttempt(Attempt attempt);
    List<Answer> findByAttemptIn(List<Attempt> attempts);
    void deleteByAttemptIn(List<Attempt> attempts);
    boolean existsByQuestion(Question question);
}
