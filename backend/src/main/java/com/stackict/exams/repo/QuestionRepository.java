package com.stackict.exams.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.Question;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    List<Question> findByPaperOrderByOrderIndexAsc(ExamPaper paper);
    long countByPaper(ExamPaper paper);
    void deleteByPaper(ExamPaper paper);

    /** One query for a whole paper list's question counts, instead of one query per paper.
     *  Each row is [paperId (Long), count (Long)]; papers with zero questions are simply absent. */
    @Query("select q.paper.id, count(q) from Question q where q.paper in :papers group by q.paper.id")
    List<Object[]> countGroupedByPaper(@Param("papers") List<ExamPaper> papers);
}
