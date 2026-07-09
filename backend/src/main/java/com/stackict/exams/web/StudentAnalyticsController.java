package com.stackict.exams.web;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
import com.stackict.exams.web.dto.StudentAnalyticsDto;
import com.stackict.exams.web.dto.StudentAnalyticsDto.GroupStatDto;
import com.stackict.exams.web.dto.StudentAnalyticsDto.TrendPointDto;

@RestController
@RequestMapping("/api/student/analytics")
@PreAuthorize("hasRole('STUDENT')")
public class StudentAnalyticsController {

    private final AttemptRepository attempts;
    private final UserRepository users;

    public StudentAnalyticsController(AttemptRepository attempts, UserRepository users) {
        this.attempts = attempts;
        this.users = users;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public StudentAnalyticsDto get(@AuthenticationPrincipal AuthUser me) {
        User student = users.findById(me.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        List<Attempt> finished = attempts.findByStudentAndStatusInOrderBySubmittedAtDesc(
                student, List.of(AttemptStatus.SUBMITTED, AttemptStatus.AUTO_SUBMITTED));

        if (finished.isEmpty()) {
            return new StudentAnalyticsDto(0, 0, 0, 0, List.of(), List.of(), List.of(), List.of());
        }

        double avg = finished.stream().mapToDouble(Attempt::getPercentage).average().orElse(0);
        double max = finished.stream().mapToDouble(Attempt::getPercentage).max().orElse(0);
        double min = finished.stream().mapToDouble(Attempt::getPercentage).min().orElse(0);

        List<GroupStatDto> byUnit = groupBy(finished, a -> {
            String u = a.getPaper().getUnit();
            return (u == null || u.isBlank()) ? "General" : u;
        });
        List<GroupStatDto> bySubject = groupBy(finished, a -> a.getPaper().getSubject());

        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyy-MM");
        List<GroupStatDto> monthly = groupBy(finished, a -> a.getSubmittedAt().atZone(ZoneOffset.UTC).format(monthFmt));
        monthly = monthly.stream().sorted(Comparator.comparing(GroupStatDto::label)).toList();

        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        List<TrendPointDto> trend = finished.stream()
                .sorted(Comparator.comparing(Attempt::getSubmittedAt))
                .map(a -> new TrendPointDto(a.getSubmittedAt().atZone(ZoneOffset.UTC).format(dateFmt),
                        a.getPaper().getTitle(), a.getPercentage()))
                .toList();

        return new StudentAnalyticsDto(finished.size(), round1(avg), round1(max), round1(min),
                byUnit, bySubject, trend, monthly);
    }

    private static List<GroupStatDto> groupBy(List<Attempt> attempts, java.util.function.Function<Attempt, String> keyFn) {
        Map<String, List<Attempt>> grouped = attempts.stream().collect(Collectors.groupingBy(keyFn));
        return grouped.entrySet().stream()
                .map(e -> new GroupStatDto(e.getKey(),
                        round1(e.getValue().stream().mapToDouble(Attempt::getPercentage).average().orElse(0)),
                        e.getValue().size()))
                .sorted(Comparator.comparing(GroupStatDto::label))
                .toList();
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
