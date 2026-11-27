package com.stackict.exams.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "question")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paper_id", nullable = false)
    private ExamPaper paper;

    @Column(nullable = false, columnDefinition = "text")
    private String questionText;

    /** Optional figure/screenshot shown with the question, stored as a data URL (data:image/png;base64,...). */
    @Column(columnDefinition = "text")
    private String questionImage;

    /** Optional data table shown with the question: JSON array of rows, each an array of cell strings. */
    @Column(columnDefinition = "text")
    private String questionTable;

    @Column(nullable = false, length = 1000)
    private String optionA;
    @Column(nullable = false, length = 1000)
    private String optionB;
    @Column(nullable = false, length = 1000)
    private String optionC;
    @Column(nullable = false, length = 1000)
    private String optionD;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Option correctOption;

    @Column(length = 2000)
    private String explanation;

    @Column(nullable = false)
    private Integer marks = 1;

    /** 1-based position within the paper (Q1, Q2, ...). */
    @Column(nullable = false)
    private Integer orderIndex;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public ExamPaper getPaper() { return paper; }
    public void setPaper(ExamPaper paper) { this.paper = paper; }

    public String getQuestionText() { return questionText; }
    public void setQuestionText(String questionText) { this.questionText = questionText; }

    public String getQuestionImage() { return questionImage; }
    public void setQuestionImage(String questionImage) { this.questionImage = questionImage; }

    public String getQuestionTable() { return questionTable; }
    public void setQuestionTable(String questionTable) { this.questionTable = questionTable; }

    public String getOptionA() { return optionA; }
    public void setOptionA(String optionA) { this.optionA = optionA; }

    public String getOptionB() { return optionB; }
    public void setOptionB(String optionB) { this.optionB = optionB; }

    public String getOptionC() { return optionC; }
    public void setOptionC(String optionC) { this.optionC = optionC; }

    public String getOptionD() { return optionD; }
    public void setOptionD(String optionD) { this.optionD = optionD; }

    public Option getCorrectOption() { return correctOption; }
    public void setCorrectOption(Option correctOption) { this.correctOption = correctOption; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public Integer getMarks() { return marks; }
    public void setMarks(Integer marks) { this.marks = marks; }

    public Integer getOrderIndex() { return orderIndex; }
    public void setOrderIndex(Integer orderIndex) { this.orderIndex = orderIndex; }
}
