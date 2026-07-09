package com.stackict.exams.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import com.stackict.exams.model.Attempt;
import com.stackict.exams.model.AttemptStatus;
import com.stackict.exams.model.User;
import com.stackict.exams.repo.AttemptRepository;
import com.stackict.exams.repo.UserRepository;
import com.stackict.exams.security.AuthUser;
import com.stackict.exams.web.dto.ResultSummaryDto;

@RestController
@RequestMapping("/api/student/results")
@PreAuthorize("hasRole('STUDENT')")
public class ResultController {

    private final AttemptRepository attempts;
    private final UserRepository users;

    public ResultController(AttemptRepository attempts, UserRepository users) {
        this.attempts = attempts;
        this.users = users;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ResultSummaryDto> history(@AuthenticationPrincipal AuthUser me) {
        User student = users.findById(me.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        List<Attempt> finished = attempts.findByStudentAndStatusInOrderBySubmittedAtDesc(
                student, List.of(AttemptStatus.SUBMITTED, AttemptStatus.AUTO_SUBMITTED));

        return finished.stream().map(a -> new ResultSummaryDto(
                a.getId(), a.getPaper().getId(), a.getPaper().getTitle(), a.getPaper().getSubject(),
                a.getPaper().getUnit(), a.getTotalMarks(), a.getMaxMarks(), a.getPercentage(), a.getGrade(),
                a.getPassed(), a.getSubmittedAt())).toList();
    }
}
