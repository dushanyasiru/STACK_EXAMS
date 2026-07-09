package com.stackict.exams.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import com.stackict.exams.web.dto.ParsedQuestionDto;

/**
 * Parses the teacher's existing MCQ paper format (see Grade10_Unit5_40_MCQ.docx):
 * - the question itself is a numbered body paragraph, e.g. "1. Any physical component..."
 * - its 4 options immediately follow as a small table (options are table cells, not body
 *   paragraphs - each cell reads like "(1)  software"), so getParagraphs() alone misses
 *   them; getBodyElements() is needed to see paragraphs and tables in true document order.
 * No answer key is expected in the document - that comes from a separate CSV upload.
 */
@Component
public class DocxQuestionParser {

    private static final Pattern QUESTION_LINE = Pattern.compile("^(\\d+)[.)]\\s*(.+)$");
    // Strips a leading option marker like "(1)", "1.", "A)", "a." from an option's cell text.
    private static final Pattern OPTION_PREFIX = Pattern.compile("^[\\(\\[]?\\s*[A-Da-d1-4]\\s*[\\)\\.\\]]\\s*");

    public List<ParsedQuestionDto> parse(InputStream in) throws IOException {
        List<ParsedQuestionDto> result = new ArrayList<>();

        try (XWPFDocument doc = new XWPFDocument(in)) {
            Integer pendingNumber = null;
            String pendingText = null;

            for (IBodyElement el : doc.getBodyElements()) {
                if (el instanceof XWPFParagraph paragraph) {
                    String text = paragraph.getText();
                    if (text == null || text.isBlank()) continue;

                    Matcher qm = QUESTION_LINE.matcher(text.trim());
                    if (qm.matches()) {
                        // A new question started before the previous one found its options table -> emit incomplete.
                        if (pendingNumber != null) {
                            result.add(incomplete(pendingNumber, pendingText));
                        }
                        pendingNumber = Integer.parseInt(qm.group(1));
                        pendingText = qm.group(2).trim();
                    }
                    // Non-question paragraphs (titles, instructions) are ignored.
                } else if (el instanceof XWPFTable table) {
                    if (pendingNumber == null) continue; // header/banner table before Q1, or a stray table

                    List<String> options = new ArrayList<>();
                    for (XWPFTableRow row : table.getRows()) {
                        for (XWPFTableCell cell : row.getTableCells()) {
                            String cellText = cell.getText();
                            if (cellText == null) continue;
                            String opt = OPTION_PREFIX.matcher(cellText.trim()).replaceFirst("").trim();
                            if (!opt.isEmpty()) options.add(opt);
                        }
                    }

                    boolean complete = options.size() == 4;
                    result.add(new ParsedQuestionDto(
                            pendingNumber,
                            pendingText,
                            options.size() > 0 ? options.get(0) : "",
                            options.size() > 1 ? options.get(1) : "",
                            options.size() > 2 ? options.get(2) : "",
                            options.size() > 3 ? options.get(3) : "",
                            complete));
                    pendingNumber = null;
                    pendingText = null;
                }
            }

            if (pendingNumber != null) {
                result.add(incomplete(pendingNumber, pendingText));
            }
        }

        return result;
    }

    private static ParsedQuestionDto incomplete(int number, String text) {
        return new ParsedQuestionDto(number, text, "", "", "", "", false);
    }
}
