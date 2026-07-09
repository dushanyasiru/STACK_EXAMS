package com.stackict.exams.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.Question;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    List<Question> findByPaperOrderByOrderIndexAsc(ExamPaper paper);
    long countByPaper(ExamPaper paper);
    void deleteByPaper(ExamPaper paper);
}
