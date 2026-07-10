package com.stackict.exams.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.stackict.exams.model.PaperStatus;
import com.stackict.exams.model.User;

public interface ExamPaperRepository extends JpaRepository<com.stackict.exams.model.ExamPaper, Long> {
    List<com.stackict.exams.model.ExamPaper> findByCreatedBy(User teacher);
    List<com.stackict.exams.model.ExamPaper> findByStatusAndGrade(PaperStatus status, Integer grade);
    boolean existsByCreatedBy(User teacher);
}
