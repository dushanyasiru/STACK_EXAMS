package com.stackict.exams.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.stackict.exams.model.AttemptStatus;
import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.User;

public interface AttemptRepository extends JpaRepository<com.stackict.exams.model.Attempt, Long> {
    Optional<com.stackict.exams.model.Attempt> findByPaperAndStudent(ExamPaper paper, User student);
    List<com.stackict.exams.model.Attempt> findByStudentAndStatusInOrderBySubmittedAtDesc(
            User student, List<AttemptStatus> statuses);
    List<com.stackict.exams.model.Attempt> findByPaperAndStatusIn(ExamPaper paper, List<AttemptStatus> statuses);
    List<com.stackict.exams.model.Attempt> findByPaper(ExamPaper paper);
    List<com.stackict.exams.model.Attempt> findByStudent(User student);
    List<com.stackict.exams.model.Attempt> findByStudentAndPaperIn(User student, List<ExamPaper> papers);
}
