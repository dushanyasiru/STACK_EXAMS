package com.stackict.exams.web;

import java.io.IOException;
import java.util.List;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import com.stackict.exams.model.ExamPaper;
import com.stackict.exams.model.Option;
import com.stackict.exams.model.Question;
import com.stackict.exams.repo.ExamPaperRepository;
import com.stackict.exams.repo.QuestionRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.service.AnswerKeyCsvParser;
import com.stackict.exams.service.DocxQuestionParser;
import com.stackict.exams.web.dto.AnswerKeyRowDto;
import com.stackict.exams.web.dto.ImportQuestionRow;
import com.stackict.exams.web.dto.ParsedQuestionDto;
import com.stackict.exams.web.dto.QuestionDto;
import com.stackict.exams.web.dto.SaveQuestionRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/teacher/papers/{paperId}/questions")
@PreAuthorize("hasRole('TEACHER')")
public class TeacherQuestionController {

    private static final int MAX_QUESTIONS = 40;

    private final ExamPaperRepository papers;
    private final QuestionRepository questions;
    private final DocxQuestionParser docxParser;
    private final AnswerKeyCsvParser answerKeyParser;

    public TeacherQuestionController(ExamPaperRepository papers, QuestionRepository questions,
                                      DocxQuestionParser docxParser, AnswerKeyCsvParser answerKeyParser) {
        this.papers = papers;
        this.questions = questions;
        this.docxParser = docxParser;
        this.answerKeyParser = answerKeyParser;
    }

    @GetMapping
    public List<QuestionDto> list(@PathVariable Long paperId, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwnedPaper(paperId, me);
        return questions.findByPaperOrderByOrderIndexAsc(paper).stream().map(this::toDto).toList();
    }

    @PostMapping
    public QuestionDto add(@PathVariable Long paperId, @Valid @RequestBody SaveQuestionRequest req,
                            @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwnedPaper(paperId, me);
        long count = questions.countByPaper(paper);
        if (count >= MAX_QUESTIONS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A paper can have at most " + MAX_QUESTIONS + " questions");
        }
        Question q = new Question();
        q.setPaper(paper);
        applyFields(q, req);
        q.setOrderIndex((int) count + 1);
        questions.save(q);
        return toDto(q);
    }

    @PutMapping("/{questionId}")
    public QuestionDto update(@PathVariable Long paperId, @PathVariable Long questionId,
                               @Valid @RequestBody SaveQuestionRequest req, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwnedPaper(paperId, me);
        Question q = loadOwnedQuestion(paper, questionId);
        applyFields(q, req);
        questions.save(q);
        return toDto(q);
    }

    @DeleteMapping("/{questionId}")
    @Transactional
    public void delete(@PathVariable Long paperId, @PathVariable Long questionId, @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwnedPaper(paperId, me);
        Question toDelete = loadOwnedQuestion(paper, questionId);
        questions.delete(toDelete);

        List<Question> remaining = questions.findByPaperOrderByOrderIndexAsc(paper);
        int order = 1;
        for (Question q : remaining) {
            q.setOrderIndex(order++);
        }
        questions.saveAll(remaining);
    }

    /** Step 1 of import: upload the .docx, get back parsed questions + options (no answers yet). */
    @PostMapping("/parse-docx")
    public List<ParsedQuestionDto> parseDocx(@PathVariable Long paperId, @RequestParam("file") MultipartFile file,
                                              @AuthenticationPrincipal AuthUser me) throws IOException {
        loadOwnedPaper(paperId, me);
        try (var in = file.getInputStream()) {
            return docxParser.parse(in);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read that .docx file: " + e.getMessage());
        }
    }

    /** Step 2 of import: upload the answer-key CSV, get back correct options matched by question number. */
    @PostMapping("/parse-answer-key")
    public List<AnswerKeyRowDto> parseAnswerKey(@PathVariable Long paperId, @RequestParam("file") MultipartFile file,
                                                 @AuthenticationPrincipal AuthUser me) throws IOException {
        loadOwnedPaper(paperId, me);
        try (var in = file.getInputStream()) {
            return answerKeyParser.parse(in);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read that answer-key CSV: " + e.getMessage());
        }
    }

    /** Step 3: commit the merged, teacher-reviewed list. Replaces this paper's existing questions. */
    @PostMapping("/import")
    @Transactional
    public List<QuestionDto> importQuestions(@PathVariable Long paperId, @Valid @RequestBody List<ImportQuestionRow> rows,
                                              @AuthenticationPrincipal AuthUser me) {
        ExamPaper paper = loadOwnedPaper(paperId, me);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No questions to import");
        }
        if (rows.size() > MAX_QUESTIONS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A paper can have at most " + MAX_QUESTIONS + " questions");
        }

        questions.deleteByPaper(paper);

        List<Question> saved = rows.stream().sorted((a, b) -> a.orderIndex().compareTo(b.orderIndex())).map(row -> {
            Question q = new Question();
            q.setPaper(paper);
            q.setOrderIndex(row.orderIndex());
            q.setQuestionText(row.questionText());
            q.setOptionA(row.optionA());
            q.setOptionB(row.optionB());
            q.setOptionC(row.optionC());
            q.setOptionD(row.optionD());
            q.setCorrectOption(parseOption(row.correctOption()));
            q.setExplanation(row.explanation());
            q.setMarks(row.marks() != null ? row.marks() : 1);
            return q;
        }).toList();

        questions.saveAll(saved);
        return saved.stream().map(this::toDto).toList();
    }

    private static void applyFields(Question q, SaveQuestionRequest req) {
        q.setQuestionText(req.questionText());
        q.setOptionA(req.optionA());
        q.setOptionB(req.optionB());
        q.setOptionC(req.optionC());
        q.setOptionD(req.optionD());
        q.setCorrectOption(parseOption(req.correctOption()));
        q.setExplanation(req.explanation());
        q.setMarks(req.marks() != null ? req.marks() : 1);
    }

    private static Option parseOption(String raw) {
        try {
            return Option.valueOf(raw.trim().toUpperCase());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correct answer must be A, B, C or D (got '" + raw + "')");
        }
    }

    private ExamPaper loadOwnedPaper(Long paperId, AuthUser me) {
        ExamPaper paper = papers.findById(paperId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paper not found"));
        if (!paper.getCreatedBy().getId().equals(me.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your paper");
        }
        return paper;
    }

    private Question loadOwnedQuestion(ExamPaper paper, Long questionId) {
        Question q = questions.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
        if (!q.getPaper().getId().equals(paper.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Question does not belong to this paper");
        }
        return q;
    }

    private QuestionDto toDto(Question q) {
        return new QuestionDto(q.getId(), q.getOrderIndex(), q.getQuestionText(), q.getOptionA(), q.getOptionB(),
                q.getOptionC(), q.getOptionD(), q.getCorrectOption().name(), q.getExplanation(), q.getMarks());
    }
}
