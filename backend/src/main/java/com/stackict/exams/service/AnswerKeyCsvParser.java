package com.stackict.exams.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.stackict.exams.web.dto.AnswerKeyRowDto;

/**
 * Parses the answer-key CSV the teacher uploads alongside the DOCX paper.
 * Expected columns (header row required): QuestionNumber, CorrectAnswer, Marks, Explanation
 * - QuestionNumber: matches the question's position in the DOCX (1, 2, 3...)
 * - CorrectAnswer: A/B/C/D (or 1/2/3/4, matching the DOCX's own (1)-(4) option numbering)
 * - Marks: optional, defaults to 1
 * - Explanation: optional
 */
@Component
public class AnswerKeyCsvParser {

    public List<AnswerKeyRowDto> parse(InputStream in) throws IOException {
        List<AnswerKeyRowDto> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line = reader.readLine(); // header, skipped
            if (line == null) return rows;

            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                List<String> cols = splitCsvLine(line);
                if (cols.isEmpty() || cols.get(0).isBlank()) continue;

                int orderIndex = Integer.parseInt(cols.get(0).trim());
                String rawAnswer = cols.size() > 1 ? cols.get(1).trim() : "";
                String correctOption = normalizeOption(rawAnswer);
                Integer marks = (cols.size() > 2 && !cols.get(2).isBlank()) ? Integer.parseInt(cols.get(2).trim()) : null;
                String explanation = cols.size() > 3 ? cols.get(3).trim() : null;

                rows.add(new AnswerKeyRowDto(orderIndex, correctOption, marks, explanation));
            }
        }
        return rows;
    }

    /** Accepts A-D or 1-4 (matching the DOCX's own numbering) and returns A-D. */
    private static String normalizeOption(String raw) {
        String v = raw.toUpperCase();
        return switch (v) {
            case "1" -> "A";
            case "2" -> "B";
            case "3" -> "C";
            case "4" -> "D";
            case "A", "B", "C", "D" -> v;
            default -> v; // left as-is; caller/import validation will reject if invalid
        };
    }

    private static List<String> splitCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(c);
                }
            } else {
                if (c == '"') inQuotes = true;
                else if (c == ',') { out.add(cur.toString()); cur.setLength(0); }
                else cur.append(c);
            }
        }
        out.add(cur.toString());
        return out;
    }
}
