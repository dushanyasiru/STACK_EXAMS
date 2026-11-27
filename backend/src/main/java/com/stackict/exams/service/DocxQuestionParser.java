package com.stackict.exams.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFPicture;
import org.apache.poi.xwpf.usermodel.XWPFPictureData;
import org.apache.poi.xwpf.usermodel.XWPFRun;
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
            StringBuilder pendingText = null;
            String pendingImage = null;
            List<List<String>> pendingTable = null;

            for (IBodyElement el : doc.getBodyElements()) {
                if (el instanceof XWPFParagraph paragraph) {
                    String text = paragraph.getText();
                    String image = firstImage(paragraph);
                    boolean blank = text == null || text.isBlank();

                    Matcher qm = blank ? null : QUESTION_LINE.matcher(text.trim());
                    if (qm != null && qm.matches()) {
                        // A new question started before the previous one found its options table -> emit incomplete.
                        if (pendingNumber != null) {
                            result.add(incomplete(pendingNumber, pendingText, pendingImage, pendingTable));
                        }
                        pendingNumber = Integer.parseInt(qm.group(1));
                        pendingText = new StringBuilder(qm.group(2).trim());
                        pendingImage = image;
                        pendingTable = null;
                    } else if (pendingNumber != null) {
                        // Continuation line / caption / figure belonging to the current question.
                        if (!blank) pendingText.append('\n').append(text.trim());
                        if (image != null && pendingImage == null) pendingImage = image;
                    }
                    // Anything before Q1 (titles, instructions) is ignored.
                } else if (el instanceof XWPFTable table) {
                    if (pendingNumber == null) continue; // header/banner table before Q1, or a stray table

                    List<List<String>> rows = new ArrayList<>();
                    List<String> flat = new ArrayList<>();
                    int prefixed = 0;
                    for (XWPFTableRow row : table.getRows()) {
                        List<String> cells = new ArrayList<>();
                        for (XWPFTableCell cell : row.getTableCells()) {
                            String cellText = cell.getText();
                            cellText = cellText == null ? "" : cellText.trim();
                            if (OPTION_PREFIX.matcher(cellText).find()) prefixed++;
                            cells.add(cellText);
                            if (!cellText.isEmpty()) flat.add(cellText);
                        }
                        rows.add(cells);
                    }

                    boolean optionsTable = flat.size() == 4 && (prefixed == 4 || prefixed == 0 && pendingTable != null)
                            || flat.size() == 4 && prefixed >= 3;
                    if (!optionsTable) {
                        // A data table that is part of the question (e.g. a spreadsheet extract).
                        pendingTable = rows;
                        continue;
                    }

                    List<String> options = new ArrayList<>();
                    for (String c : flat) options.add(OPTION_PREFIX.matcher(c).replaceFirst("").trim());

                    result.add(new ParsedQuestionDto(
                            pendingNumber,
                            pendingText.toString(),
                            pendingImage,
                            toJson(pendingTable),
                            options.get(0), options.get(1), options.get(2), options.get(3),
                            true));
                    pendingNumber = null;
                    pendingText = null;
                    pendingImage = null;
                    pendingTable = null;
                }
            }

            if (pendingNumber != null) {
                result.add(incomplete(pendingNumber, pendingText, pendingImage, pendingTable));
            }
        }

        return result;
    }

    /** First embedded png/jpeg/gif picture in the paragraph as a data URL, or null (EMF/WMF are skipped). */
    private static String firstImage(XWPFParagraph paragraph) {
        for (XWPFRun run : paragraph.getRuns()) {
            for (XWPFPicture pic : run.getEmbeddedPictures()) {
                XWPFPictureData data = pic.getPictureData();
                String mime = switch (data.getPictureTypeEnum()) {
                    case PNG -> "image/png";
                    case JPEG -> "image/jpeg";
                    case GIF -> "image/gif";
                    default -> null;
                };
                if (mime != null) {
                    return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(data.getData());
                }
            }
        }
        return null;
    }

    /** Rows of cells as a JSON array of arrays, or null when there is no table. */
    static String toJson(List<List<String>> rows) {
        if (rows == null || rows.isEmpty()) return null;
        StringBuilder sb = new StringBuilder("[");
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) sb.append(',');
            sb.append('[');
            List<String> cells = rows.get(r);
            for (int c = 0; c < cells.size(); c++) {
                if (c > 0) sb.append(',');
                String cell = cells.get(c).replace("\\", "\\\\").replace("\"", "\\\"")
                        .replace("\r", "").replace("\n", "\n").replace("\t", " ");
                sb.append('"').append(cell).append('"');
            }
            sb.append(']');
        }
        return sb.append(']').toString();
    }

    private static ParsedQuestionDto incomplete(int number, StringBuilder text, String image, List<List<String>> table) {
        return new ParsedQuestionDto(number, text.toString(), image, toJson(table), "", "", "", "", false);
    }
}
