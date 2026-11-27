package com.stackict.exams.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFStreamEngine;
import org.apache.pdfbox.contentstream.operator.DrawObject;
import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.contentstream.operator.state.Concatenate;
import org.apache.pdfbox.contentstream.operator.state.Restore;
import org.apache.pdfbox.contentstream.operator.state.Save;
import org.apache.pdfbox.contentstream.operator.state.SetGraphicsStateParameters;
import org.apache.pdfbox.contentstream.operator.state.SetMatrix;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.util.Matrix;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;

import com.stackict.exams.web.dto.AnswerKeyRowDto;
import com.stackict.exams.web.dto.ParsedQuestionDto;

/**
 * Parses an MCQ paper (and its answer key) supplied as a text PDF.
 *
 * Handles the layout of the Stack ICT papers:
 *  - questions numbered "01 Which...", options "(1) ... (2) ..." several to a line, wrapped lines;
 *  - a figure/table/screenshot between a question and its options -> cropped from the page as a PNG;
 *  - shared stimulus blocks ("Questions 19 to 21 are based on the following ...") -> cropped once and
 *    attached to every question in the range (or prepended as text when it is just a sentence);
 *  - options that are pictures only (e.g. toolbar icons) -> the options row is cropped as the question
 *    image and the options become "Option 1".."Option 4".
 * Scanned PDFs have no text layer and cannot be read (they need OCR).
 */
@Component
public class PdfQuestionParser {

    private static final Pattern QUESTION_LINE = Pattern.compile("^(\\d{1,3})(?:[.)]\\s*|\\s+)(\\S.*)$");
    private static final Pattern PAGE_NOISE = Pattern.compile("^(page\\s*)?\\d+(\\s*(/|of)\\s*\\d+)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern STIM_HEADER = Pattern.compile(
            "(?i)^[^A-Za-z0-9]*(?:[A-Za-z ,'\u2019]{0,80}?\\s)?questions?\\s+((?:\\d+\\s*(?:,|and|to|-|\u2013|&)?\\s*)+)(.*)$");
    private static final Pattern ANSWER_LINE = Pattern.compile("^Answer:\\s*\\(?([1-4A-Da-d])\\)?\\s*(.*)$");
    private static final Pattern GRID_Q = Pattern.compile("^Q\\s+(\\d+(?:\\s+\\d+)*)$");
    private static final Pattern GRID_A = Pattern.compile("^Ans\\s+(\\d+(?:\\s+\\d+)*)$");

    private static final float RENDER_DPI = 150f;
    private static final float POINTS_PER_INCH = 72f;
    private static final int MAX_IMAGE_WIDTH = 1100;
    /** Vertical whitespace (points) between lines that means a picture sits there. */
    private static final float FIGURE_GAP = 40f;
    /** A wrapped line sits within this many line-heights of the previous one; further away = new block/heading. */
    private static final float CONT_FACTOR = 2.8f;
    private static final int MAX_WRAPS = 3;
    /** At 150 dpi: about 30pt. Anything shorter is not a figure. */
    private static final int MIN_FIGURE_PX = 60;
    /** Empty stretch (points) above a question that means a figure/table sits there. */
    private static final float ABOVE_GAP = 60f;
    /** The same, measured from the top of a page when the question starts the page. */
    private static final float ABOVE_PAGE_TOP = 95f;
    private static final int MAX_OPTION_CHARS = 400;

    /** An embedded picture's position on its page, in points measured from the top-left. */
    private record Box(int page, float top, float bottom, float left, float right) {}

    /** `arrowText` = text with every inline picture written as " → "; `inlineImg` = the line has inline pictures. */
    private record Line(int page, float top, float bottom, String text, float pageH, float left, float right,
                        String arrowText, boolean inlineImg) {}

    private static class Draft {
        int number;
        Line questionLine;
        int firstIdx;       // index of the question line in the page-line list
        int lastIdx;
        Line lastLine;      // the last line actually attached to this question
        final List<Line> lines = new ArrayList<>(); // every line attached to this question
        final List<Line> extra = new ArrayList<>();
        Line firstOptionLine;
        final List<StringBuilder> options = new ArrayList<>();
        int wraps;          // wrapped lines appended to the current option
        boolean overflow;   // an option ran away (e.g. the paper carries on into other text)
        String image;
    }

    private static class Stim {
        int from, to;
        final List<Line> lines = new ArrayList<>();
    }

    /* ======================= paper ======================= */

    public List<ParsedQuestionDto> parse(InputStream in) throws IOException {
        try (PDDocument doc = Loader.loadPDF(in.readAllBytes())) {
            List<Box> boxes = extractImages(doc, 8f);
            List<Line> lines = mergeNumberLines(extractLines(doc, boxes));
            if (lines.stream().mapToInt(l -> l.text().length()).sum() < 50) {
                throw new IOException("This PDF has no text layer (it looks scanned). Use a text PDF or the .docx version.");
            }
            Set<Integer> noise = noiseIndexes(lines, doc.getNumberOfPages());
            PDFRenderer renderer = new PDFRenderer(doc);

            List<Draft> drafts = new ArrayList<>();
            List<Object[]> stimuli = new ArrayList<>(); // {Stim, Integer endIdx}
            Draft cur = null;
            Stim stim = null;
            int lastNumber = 0;
            Line prev = null;

            for (int i = 0; i < lines.size(); i++) {
                if (noise.contains(i)) continue;
                Line line = lines.get(i);
                String t = line.text();
                Line before = prev;
                prev = line;

                // 1) a stimulus header ("Questions 25 to 28 are based on ...") starts a shared block
                Matcher sm = STIM_HEADER.matcher(t);
                if (sm.matches() && looksLikeStimulus(t)) {
                    if (stim != null) stimuli.add(new Object[]{stim, i});
                    stim = newStim(sm.group(1));
                    stim.lines.add(line);
                    continue;
                }

                // 2) the next numbered question ends any open stimulus and starts a draft
                Matcher qm = QUESTION_LINE.matcher(t);
                if (qm.matches() && Integer.parseInt(qm.group(1)) == lastNumber + 1) {
                    if (stim != null) { stimuli.add(new Object[]{stim, i}); stim = null; }
                    cur = new Draft();
                    cur.number = Integer.parseInt(qm.group(1));
                    lastNumber = cur.number;
                    cur.questionLine = line;
                    cur.firstIdx = i;
                    cur.extra.add(new Line(line.page(), line.top(), line.bottom(), qm.group(2).trim(), line.pageH(), line.left(), line.right(), qm.group(2).trim(), line.inlineImg()));
                    cur.lastIdx = i;
                    cur.lastLine = line;
                    cur.lines.add(line);
                    drafts.add(cur);
                    continue;
                }

                if (stim != null) { stim.lines.add(line); continue; }
                if (cur == null) continue; // title / instructions before Q1

                // 3) options
                int idx = cur.options.size();
                if (idx < 4 && markerAtStart(idx).matcher(t).lookingAt()) {
                    readOptions(line.arrowText(), cur);
                    cur.wraps = 0;
                    if (cur.firstOptionLine == null) cur.firstOptionLine = line;
                    cur.lastIdx = i;
                    cur.lastLine = line;
                    cur.lines.add(line);
                    continue;
                }

                // 4) text between the question and its first option
                if (cur.options.isEmpty()) {
                    cur.extra.add(line);
                    cur.lastIdx = i;
                    cur.lastLine = line;
                    cur.lines.add(line);
                    continue;
                }

                // 5) a wrapped option line, or a section heading (ignored)
                boolean sameBlock = continues(cur.lastLine, line);
                boolean carriesOver = cur.lastLine != null && cur.lastLine.page() != line.page() && cur.options.size() < 4;
                if ((sameBlock || carriesOver) && !cur.overflow) {
                    StringBuilder last = cur.options.get(cur.options.size() - 1);
                    // A real option wraps at most a few lines; beyond that we have run into other text.
                    if (++cur.wraps > MAX_WRAPS || last.length() + t.length() > MAX_OPTION_CHARS) {
                        if (cur.options.size() == 4) cur.overflow = true;
                    } else {
                        last.append(' ').append(line.arrowText());
                        cur.lastIdx = i;
                        cur.lastLine = line;
                    cur.lines.add(line);
                    }
                }
            }
            if (stim != null) stimuli.add(new Object[]{stim, lines.size()});

            // Render figures
            Map<Integer, Draft> byNumber = new HashMap<>();
            for (Draft d : drafts) byNumber.put(d.number, d);
            for (int k = 0; k < drafts.size(); k++) {
                drafts.get(k).image = ownImage(doc, renderer, lines, noise, boxes, drafts.get(k), k > 0 ? drafts.get(k - 1) : null);
            }

            Map<Integer, String> prependText = new HashMap<>();
            for (Object[] pair : stimuli) {
                Stim s = (Stim) pair[0];
                int endIdx = (Integer) pair[1];
                Line header = s.lines.get(0);
                Line endLine = endIdx < lines.size() ? lines.get(endIdx) : null;
                int endPage = endLine != null ? endLine.page() : header.page();
                Line lastStim = s.lines.get(s.lines.size() - 1);
                float bottom = endPage == header.page() && endLine != null ? endLine.top() : pageHeight(doc, header.page());
                boolean figure = s.lines.size() > 2 || endPage != header.page()
                        || bottom - lastStim.bottom() > FIGURE_GAP;
                if (!figure) {
                    String text = String.join(" ", s.lines.stream().map(Line::text).toList());
                    for (int n = s.from; n <= s.to; n++) prependText.merge(n, text, (x, y) -> x);
                } else {
                    // The block may run over a page break (header at the foot of one page, chart at the top of the next).
                    List<BufferedImage> parts = new ArrayList<>();
                    for (int pg = header.page(); pg <= endPage; pg++) {
                        float top = pg == header.page() ? header.top() - 10 : headerBottom(lines, noise, pg, doc);
                        float bot = pg == endPage && endLine != null ? endLine.top() - 10 : footerTop(lines, noise, pg, doc);
                        BufferedImage part = regionImage(renderer, pg, top, bot);
                        if (part != null) parts.add(part);
                    }
                    String img = encode(stack(parts));
                    if (img != null) for (int n = s.from; n <= s.to; n++) {
                        Draft d = byNumber.get(n);
                        if (d != null) d.image = img;
                    }
                }
            }

            List<ParsedQuestionDto> result = new ArrayList<>();
            for (Draft d : drafts) {
                String text = String.join("\n", d.extra.stream().map(Line::text).toList());
                if (prependText.containsKey(d.number)) text = prependText.get(d.number) + "\n\n" + text;
                String a = opt(d, 0), b = opt(d, 1), c = opt(d, 2), e = opt(d, 3);
                boolean complete = d.options.size() == 4
                        && d.options.stream().allMatch(o -> o.length() <= MAX_OPTION_CHARS);
                result.add(new ParsedQuestionDto(d.number, text, d.image, null, a, b, c, e, complete));
            }
            return result;
        }
    }

    /** Mostly plain printable text. Watermarks and other-script fragments come through as ?/U+FFFD noise. */
    private static boolean readable(String t) {
        if (t.isEmpty()) return false;
        int ok = 0;
        for (char c : t.toCharArray()) {
            if ((c >= 0x20 && c <= 0x7E) || "\u2018\u2019\u201c\u201d\u2013\u2014\u00d7\u00f7\u2264\u2265\u2260\u2192\u00b0\u00b2\u00b3\u00a0".indexOf(c) >= 0) ok++;
        }
        long odd = t.chars().filter(c -> c == '?' || c == 0xFFFD).count();
        return ok >= 0.9 * t.length() && odd <= 0.1 * t.length();
    }

    /** True when `line` is the wrapped continuation of `before` (same page, tight vertical spacing). */
    private static boolean continues(Line before, Line line) {
        if (before == null || before.page() != line.page()) return false;
        float h = Math.max(4f, before.bottom() - before.top());
        float h2 = line.bottom() - line.top();
        if (Math.abs(h2 - h) > 0.3f * h) return false; // different font size: footer, heading, other text
        if (!readable(line.text())) return false;      // watermark / unreadable fragments
        return line.top() - before.bottom() <= CONT_FACTOR * h;
    }

    private static boolean looksLikeStimulus(String t) {
        String l = t.toLowerCase();
        return l.contains("based on") || l.contains("consider") || l.contains("following") || l.contains("refer")
                || l.contains("answer");
    }

    private static Stim newStim(String numbers) {
        Stim s = new Stim();
        Matcher m = Pattern.compile("\\d+").matcher(numbers);
        int min = Integer.MAX_VALUE, max = 0;
        while (m.find()) {
            int n = Integer.parseInt(m.group());
            min = Math.min(min, n);
            max = Math.max(max, n);
        }
        s.from = min;
        s.to = max;
        return s;
    }

    /** Marker for option idx at the very start of a line: "(1)", "1)", "(A)", "A)". */
    private static Pattern markerAtStart(int idx) {
        return Pattern.compile("\\(?(?:" + (idx + 1) + "|" + (char) ('A' + idx) + "|" + (char) ('a' + idx) + ")\\)\\s*");
    }

    private static Pattern markerInside(int idx) {
        return Pattern.compile("(?<!\\S)\\(?(?:" + (idx + 1) + "|" + (char) ('A' + idx) + "|" + (char) ('a' + idx) + ")\\)\\s*");
    }

    /** Splits "(1) a (2) b" style lines into the draft's options, continuing from the ones already read. */
    private static void readOptions(String t, Draft d) {
        int idx = d.options.size();
        Matcher first = markerAtStart(idx).matcher(t);
        first.lookingAt();
        int start = first.end();
        while (true) {
            int next = idx + 1;
            Matcher nm = next < 4 ? markerInside(next).matcher(t) : null;
            if (nm != null && nm.find(start)) {
                d.options.add(new StringBuilder(t.substring(start, nm.start()).trim()));
                idx = next;
                start = nm.end();
            } else {
                d.options.add(new StringBuilder(t.substring(start).trim()));
                return;
            }
        }
    }

    private static String opt(Draft d, int i) {
        return i < d.options.size() ? d.options.get(i).toString().trim() : "";
    }

    /** Figure between the question and its options, or the options row itself when the options are pictures. */
    private String ownImage(PDDocument doc, PDFRenderer renderer, List<Line> lines, Set<Integer> noise, List<Box> boxes, Draft d, Draft prev) throws IOException {
        // Options that are only pictures: all four markers, no text.
        boolean iconOptions = d.options.size() == 4
                && d.options.stream().allMatch(o -> o.toString().replace("→", "").isBlank());
        if (iconOptions) {
            Line last = d.extra.get(d.extra.size() - 1);
            Line firstOpt = d.firstOptionLine;
            float top = firstOpt.page() == last.page() ? Math.max(last.bottom() - 1, firstOpt.top() - 12) : headerBottom(lines, noise, firstOpt.page(), doc);
            float bottom = boundTop(doc, lines, d.lastIdx, firstOpt.page());
            for (int i = 0; i < 4; i++) d.options.set(i, new StringBuilder("Option " + (i + 1)));
            return encode(regionImage(renderer, firstOpt.page(), top, bottom));
        }

        // Pictures sitting inline with the question's own text (a labelled row of icons): crop that band.
        List<Line> inlineStem = d.extra.stream().skip(1).filter(Line::inlineImg).toList();
        if (!inlineStem.isEmpty()) {
            float top = Float.MAX_VALUE, bottom = 0;
            int page = inlineStem.get(0).page();
            for (Line l : inlineStem) {
                for (Box b : boxes) {
                    if (b.page() == l.page() && b.bottom() > l.top() - 2 && b.top() < l.bottom() + 2) {
                        top = Math.min(top, b.top()); bottom = Math.max(bottom, b.bottom());
                    }
                }
            }
            if (bottom > 0) {
                final float t0 = top - 8, t1 = bottom + 8;
                String img = encode(regionImage(renderer, page, t0, t1));
                if (img != null) {
                    // The band is shown as a picture, so drop its (duplicate) text lines from the question text.
                    d.extra.subList(1, d.extra.size()).removeIf(l -> l.page() == page && l.bottom() > t0 && l.top() < t1);
                    return img;
                }
            }
        }

        // Pictures embedded in the PDF that sit beside, inside or directly above this question.
        Line q = d.questionLine;
        float pageH = pageHeight(doc, q.page());
        float qTop = q.top() - 6;
        float spanBottom = d.lastLine != null && d.lastLine.page() == q.page() ? d.lastLine.bottom() + 6 : pageH;
        float floor = prev != null && prev.lastLine != null && prev.lastLine.page() == q.page() ? prev.lastLine.bottom() : 0f;
        List<Box> mine = new ArrayList<>();
        for (Box b : boxes) {
            if (b.page() != q.page()) continue;
            if (b.right() - b.left() < 25 || b.bottom() - b.top() < 25) continue;
            float h = b.bottom() - b.top();
            float overlap = Math.min(b.bottom(), spanBottom) - Math.max(b.top(), qTop);
            boolean inlineSymbol = false;
            for (Line tl : d.lines) {
                if (tl.page() == b.page() && tl.right() > b.left() + 2 && tl.left() < b.right() - 2
                        && tl.bottom() > b.top() + 2 && tl.top() < b.bottom() - 2) { inlineSymbol = true; break; }
            }
            if (inlineSymbol) continue;
            boolean beside = overlap >= 0.4f * h;
            boolean above = b.bottom() <= qTop + 6 && qTop - b.bottom() <= 60 && b.top() >= floor - 2;
            if (beside || above) mine.add(b);
        }
        if (!mine.isEmpty()) {
            float top = Float.MAX_VALUE, bottom = 0, left = Float.MAX_VALUE, right = 0;
            for (Box b : mine) { top = Math.min(top, b.top()); bottom = Math.max(bottom, b.bottom()); left = Math.min(left, b.left()); right = Math.max(right, b.right()); }
            float pad = 2;
            String img = encode(regionImage(renderer, q.page(), top - pad, bottom + pad, left - pad, right + pad));
            if (img != null) return img;
        }

        // The question text ends on one page and its options start on the next: a figure may fill
        // the top of the next page (vector drawings have no embedded picture to detect).
        if (d.firstOptionLine != null) {
            Line lastText = d.extra.get(d.extra.size() - 1);
            if (d.firstOptionLine.page() != lastText.page()) {
                int pg = d.firstOptionLine.page();
                float top = headerBottom(lines, noise, pg, doc), bottom = d.firstOptionLine.top() - 4;
                if (bottom - top > 30) {
                    String img = encodeFigure(regionImage(renderer, pg, top, bottom));
                    if (img != null) return img;
                }
            }
        }

        // A figure or table sitting above the question text (no heading, no embedded picture).
        {
            // (1) several stray text lines between the previous question and this one = a table/figure's own text;
            // a section heading is a single stray line, so it does not count.
            int from = prev != null ? prev.lastIdx + 1 : 0;
            Line firstStray = null;
            int strays = 0;
            for (int j = from; j < d.firstIdx; j++) {
                if (noise.contains(j)) continue;
                Line l = lines.get(j);
                if (l.page() != q.page()) continue;
                if (firstStray == null) firstStray = l;
                strays++;
            }
            if (prev != null && strays >= 3) {
                String img = encodeFigure(regionImage(renderer, q.page(), firstStray.top() - 6, q.top() - 10));
                if (img != null) return img;
            }

            // (2) a big empty stretch above the question (a vector drawing with no text of its own)
            Line before = null;
            for (int j = d.firstIdx - 1; j >= 0; j--) {
                if (!noise.contains(j)) { before = lines.get(j); break; }
            }
            if (before != null && before.page() == q.page()) {
                if (q.top() - before.bottom() > ABOVE_GAP) {
                    String img = encodeFigure(regionImage(renderer, q.page(), before.bottom() + 4, q.top() - 10));
                    if (img != null) return img;
                }
            } else {
                float top = headerBottom(lines, noise, q.page(), doc);
                if (q.top() - top > ABOVE_PAGE_TOP) {
                    String img = encodeFigure(regionImage(renderer, q.page(), top, q.top() - 10));
                    if (img != null) return img;
                }
            }
        }

        // A big vertical gap between consecutive lines of this question = a picture sits there.
        List<Line> seq = new ArrayList<>(d.extra);
        if (d.firstOptionLine != null) seq.add(d.firstOptionLine);
        float bestGap = FIGURE_GAP, gapTop = 0, gapBottom = 0;
        int gapPage = -1;
        for (int i = 1; i < seq.size(); i++) {
            Line a = seq.get(i - 1), b = seq.get(i);
            if (a.page() != b.page()) continue;
            float gap = b.top() - a.bottom();
            if (gap > bestGap) { bestGap = gap; gapTop = a.bottom(); gapBottom = b.top(); gapPage = a.page(); }
        }
        if (gapPage < 0) return null;
        return encode(regionImage(renderer, gapPage, gapTop + 3, gapBottom - 3));
    }

    /** Top of the line that follows this draft on the same page, else the page's bottom edge. */
    private static float boundTop(PDDocument doc, List<Line> lines, int lastIdx, int page) {
        if (lastIdx + 1 < lines.size() && lines.get(lastIdx + 1).page() == page) return lines.get(lastIdx + 1).top() - 10;
        return pageHeight(doc, page);
    }

    private static float pageHeight(PDDocument doc, int page) {
        return doc.getPage(page).getMediaBox().getHeight();
    }

    /* ======================= answer key ======================= */

    /** Reads a PDF answer key: the "Quick Answer Grid" (Q ... / Ans ...) plus each "Answer: (n) explanation". */
    public List<AnswerKeyRowDto> parseAnswerKey(InputStream in) throws IOException {
        try (PDDocument doc = Loader.loadPDF(in.readAllBytes())) {
            List<Line> lines = mergeNumberLines(extractLines(doc, List.of()));
            Set<Integer> noise = noiseIndexes(lines, doc.getNumberOfPages());

            Map<Integer, String> answers = new TreeMap<>();
            Map<Integer, StringBuilder> explanations = new HashMap<>();
            int lastNumber = 0, openFor = -1;
            Line prev = null;
            List<Integer> gridQ = null;

            for (int i = 0; i < lines.size(); i++) {
                if (noise.contains(i)) continue;
                Line line = lines.get(i);
                String t = line.text();
                Line before = prev;
                prev = line;

                Matcher gq = GRID_Q.matcher(t);
                if (gq.matches()) { gridQ = ints(gq.group(1)); openFor = -1; continue; }
                Matcher ga = GRID_A.matcher(t);
                if (ga.matches() && gridQ != null) {
                    List<Integer> a = ints(ga.group(1));
                    if (a.size() == gridQ.size()) {
                        for (int k = 0; k < a.size(); k++) answers.put(gridQ.get(k), optionFor(String.valueOf(a.get(k))));
                    }
                    gridQ = null;
                    continue;
                }

                Matcher qm = QUESTION_LINE.matcher(t);
                if (qm.matches() && Integer.parseInt(qm.group(1)) == lastNumber + 1) {
                    lastNumber = Integer.parseInt(qm.group(1));
                    openFor = -1;
                    continue;
                }
                Matcher am = ANSWER_LINE.matcher(t);
                if (am.matches() && lastNumber > 0) {
                    answers.putIfAbsent(lastNumber, optionFor(am.group(1)));
                    explanations.put(lastNumber, new StringBuilder(am.group(2).trim()));
                    openFor = lastNumber;
                    continue;
                }
                if (openFor > 0 && continues(before, line)) {
                    explanations.get(openFor).append(' ').append(t);
                } else {
                    openFor = -1;
                }
            }

            List<AnswerKeyRowDto> rows = new ArrayList<>();
            for (var e : answers.entrySet()) {
                StringBuilder ex = explanations.get(e.getKey());
                String text = ex == null || ex.length() == 0 ? null : ex.toString().trim();
                if (text != null && text.length() > 2000) text = text.substring(0, 2000);
                rows.add(new AnswerKeyRowDto(e.getKey(), e.getValue(), null, text));
            }
            return rows;
        }
    }

    private static List<Integer> ints(String s) {
        List<Integer> out = new ArrayList<>();
        for (String p : s.trim().split("\\s+")) out.add(Integer.parseInt(p));
        return out;
    }

    private static String optionFor(String raw) {
        return switch (raw.toUpperCase()) {
            case "1" -> "A";
            case "2" -> "B";
            case "3" -> "C";
            case "4" -> "D";
            default -> raw.toUpperCase();
        };
    }

    /* ======================= rendering ======================= */

    /** Renders [topPt, bottomPt] of a page and trims blank margins; null if the area is blank. */
    private BufferedImage regionImage(PDFRenderer renderer, int page, float topPt, float bottomPt) {
        return regionImage(renderer, page, topPt, bottomPt, 18f, Float.MAX_VALUE);
    }

    /** As above, limited to [leftPt, rightPt] horizontally (rightPt = MAX means "page width minus the 18pt margin"). */
    private BufferedImage regionImage(PDFRenderer renderer, int page, float topPt, float bottomPt, float leftPt, float rightPt) {
        try {
            BufferedImage full = renderer.renderImageWithDPI(page, RENDER_DPI);
            float scale = RENDER_DPI / POINTS_PER_INCH;
            int y0 = Math.max(0, Math.round(topPt * scale));
            int y1 = Math.min(full.getHeight(), Math.round(bottomPt * scale));
            int x0 = Math.max(0, Math.round(leftPt * scale));
            int x1 = rightPt == Float.MAX_VALUE ? full.getWidth() - Math.round(18 * scale)
                    : Math.min(full.getWidth(), Math.round(rightPt * scale));
            if (y1 - y0 < 15 || x1 - x0 < 15) return null;
            return trimWhitespace(full.getSubimage(x0, y0, x1 - x0, y1 - y0));
        } catch (IOException e) {
            return null;
        }
    }

    /** Joins region images top-to-bottom (a block that continues onto the next page). */
    private static BufferedImage stack(List<BufferedImage> parts) {
        if (parts.isEmpty()) return null;
        if (parts.size() == 1) return parts.get(0);
        int w = parts.stream().mapToInt(BufferedImage::getWidth).max().orElse(1);
        int h = parts.stream().mapToInt(BufferedImage::getHeight).sum() + 10 * (parts.size() - 1);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = out.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, w, h);
        int y = 0;
        for (BufferedImage p : parts) { g.drawImage(p, 0, y, null); y += p.getHeight() + 10; }
        g.dispose();
        return out;
    }

    /** Like encode(), but rejects slivers (stray table borders) shorter than MIN_FIGURE_PX. */
    private static String encodeFigure(BufferedImage img) {
        if (img == null || img.getHeight() < MIN_FIGURE_PX) return null;
        return encode(img);
    }

    private static String encode(BufferedImage img) {
        if (img == null) return null;
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(downscale(img), "png", out);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            return null;
        }
    }

    /** Bottom edge of any running header on this page (so a crop starting at the page top skips it). */
    private static float headerBottom(List<Line> lines, Set<Integer> noise, int page, PDDocument doc) {
        float limit = pageHeight(doc, page) * 0.15f, b = 0;
        for (int i : noise) { Line l = lines.get(i); if (l.page() == page && l.top() < limit) b = Math.max(b, l.bottom() + 4); }
        return b;
    }

    /** Top edge of any running footer on this page, else the page's bottom edge. */
    private static float footerTop(List<Line> lines, Set<Integer> noise, int page, PDDocument doc) {
        float limit = pageHeight(doc, page) * 0.8f, t = pageHeight(doc, page);
        for (int i : noise) { Line l = lines.get(i); if (l.page() == page && l.top() > limit) t = Math.min(t, l.top() - 4); }
        return t;
    }

    /** Crops blank margins so the image hugs the figure/table; null when the region is empty. */
    private static BufferedImage trimWhitespace(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = img.getRGB(x, y);
                int r = (rgb >> 16) & 0xff, g = (rgb >> 8) & 0xff, b = rgb & 0xff;
                if (r < 245 || g < 245 || b < 245) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < 0) return null;
        int pad = 8;
        minX = Math.max(0, minX - pad); minY = Math.max(0, minY - pad);
        maxX = Math.min(w - 1, maxX + pad); maxY = Math.min(h - 1, maxY + pad);
        return img.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    private static BufferedImage downscale(BufferedImage img) {
        if (img.getWidth() <= MAX_IMAGE_WIDTH) return img;
        int w = MAX_IMAGE_WIDTH;
        int h = Math.round(img.getHeight() * (w / (float) img.getWidth()));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        var g = out.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /* ======================= embedded pictures ======================= */

    /** Finds where raster pictures are drawn on a page. */
    private static class ImageLocator extends PDFStreamEngine {
        final List<float[]> found = new ArrayList<>(); // {x, yFromBottom, width, height} in points

        ImageLocator() {
            addOperator(new Concatenate(this));
            addOperator(new DrawObject(this));
            addOperator(new SetGraphicsStateParameters(this));
            addOperator(new Save(this));
            addOperator(new Restore(this));
            addOperator(new SetMatrix(this));
        }

        @Override
        protected void processOperator(Operator operator, List<COSBase> operands) throws IOException {
            if ("Do".equals(operator.getName()) && !operands.isEmpty() && operands.get(0) instanceof COSName name) {
                PDXObject x = getResources().getXObject(name);
                if (x instanceof PDImageXObject) {
                    Matrix m = getGraphicsState().getCurrentTransformationMatrix();
                    found.add(new float[]{m.getTranslateX(), m.getTranslateY(),
                            Math.abs(m.getScalingFactorX()), Math.abs(m.getScalingFactorY())});
                    return;
                } else if (x instanceof PDFormXObject form) {
                    showForm(form);
                    return;
                }
            }
            super.processOperator(operator, operands);
        }
    }

    /** Pictures large enough to be figures, excluding page-wide backdrops, margin furniture and per-page repeats. */
    private static List<Box> extractImages(PDDocument doc, float minSize) {
        List<Box> all = new ArrayList<>();
        for (int p = 0; p < doc.getNumberOfPages(); p++) {
            PDPage page = doc.getPage(p);
            float h = page.getMediaBox().getHeight(), w = page.getMediaBox().getWidth();
            ImageLocator loc = new ImageLocator();
            try {
                loc.processPage(page);
            } catch (Exception e) {
                continue;
            }
            for (float[] f : loc.found) {
                float bw = f[2], bh = f[3];
                if (bw < minSize || bh < minSize) continue;
                if (bw > 0.85f * w && bh > 0.5f * h) continue;
                float top = h - (f[1] + bh);
                if (top < 0.03f * h || top + bh > 0.94f * h) continue;
                all.add(new Box(p, top, top + bh, f[0], f[0] + bw));
            }
        }
        // Logos/watermarks repeat at the same spot on many pages.
        Map<String, Set<Integer>> pagesBySpot = new HashMap<>();
        for (Box b : all) {
            String key = Math.round(b.left() / 4) + ":" + Math.round(b.top() / 4) + ":" + Math.round((b.right() - b.left()) / 4);
            pagesBySpot.computeIfAbsent(key, k -> new HashSet<>()).add(b.page());
        }
        List<Box> out = new ArrayList<>();
        for (Box b : all) {
            String key = Math.round(b.left() / 4) + ":" + Math.round(b.top() / 4) + ":" + Math.round((b.right() - b.left()) / 4);
            if (pagesBySpot.get(key).size() < 3) out.add(b);
        }
        return out;
    }

    /* ======================= text extraction ======================= */

    private static List<Line> extractLines(PDDocument doc, List<Box> boxes) throws IOException {
        List<Line> lines = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void writeString(String text, List<TextPosition> positions) throws IOException {
                if (text == null || text.isBlank() || positions.isEmpty()) return;
                float top = Float.MAX_VALUE, bottom = 0, left = Float.MAX_VALUE, right = 0;
                for (TextPosition p : positions) {
                    top = Math.min(top, p.getYDirAdj() - p.getHeightDir());
                    bottom = Math.max(bottom, p.getYDirAdj());
                    left = Math.min(left, p.getXDirAdj());
                    right = Math.max(right, p.getXDirAdj() + p.getWidthDirAdj());
                }
                int page = getCurrentPageNo() - 1;

                // Pictures drawn on this text line, between two glyphs or just after the last one.
                List<Box> onLine = new ArrayList<>();
                for (Box bx : boxes) {
                    if (bx.page() == page && bx.bottom() > top && bx.top() < bottom + 2) onLine.add(bx);
                }
                java.util.TreeSet<Integer> insertAt = new java.util.TreeSet<>();
                if (!onLine.isEmpty()) {
                    int idx = 0;
                    for (int i = 0; i < positions.size(); i++) {
                        TextPosition tp = positions.get(i);
                        String u = tp.getUnicode();
                        int at = u == null || u.isEmpty() ? -1 : text.indexOf(u, idx);
                        if (at < 0) continue;
                        if (i > 0) {
                            TextPosition pv = positions.get(i - 1);
                            float gapStart = pv.getXDirAdj() + pv.getWidthDirAdj(), gapEnd = tp.getXDirAdj();
                            for (Box bx : onLine) {
                                if (bx.left() >= gapStart - 4 && bx.right() <= gapEnd + 4) insertAt.add(at);
                            }
                        }
                        idx = at + u.length();
                    }
                    for (Box bx : onLine) {
                        if (bx.left() >= right - 4 && bx.left() <= right + 60) insertAt.add(text.length());
                    }
                }

                StringBuilder arrow = new StringBuilder(text);
                for (int at : insertAt.descendingSet()) arrow.insert(Math.min(at, arrow.length()), " → ");
                // Arrows drawn as vector shapes leave a long run of blank space between the words:
                // "Click A           Click B". (A run before an option marker "(2)" is just column spacing.)
                String arrowStr = arrow.toString().replaceAll("\\s{6,}(?!\\(?[1-4A-Da-d]\\))(?=\\S)", " → ");
                lines.add(new Line(page, top, bottom, text.trim().replaceAll("\\s+", " "),
                        getCurrentPage().getMediaBox().getHeight(), left, right,
                        arrowStr.trim().replaceAll("\\s+", " "), !insertAt.isEmpty()));
            }
        };
        stripper.setSortByPosition(true);
        stripper.getText(doc);
        return lines;
    }

    /**
     * Some PDFs emit the question number ("28.") and the question sentence as two separate text lines
     * even though they share a baseline. Join them back into one line so the question is recognised.
     */
    private static List<Line> mergeNumberLines(List<Line> in) {
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            Line l = in.get(i);
            if (l.text().matches("\\d{1,3}[.)]") && i + 1 < in.size()) {
                Line n = in.get(i + 1);
                if (n.page() == l.page() && Math.abs(n.bottom() - l.bottom()) < 4f && n.left() >= l.right() - 1) {
                    out.add(new Line(l.page(), Math.min(l.top(), n.top()), Math.max(l.bottom(), n.bottom()),
                            l.text() + " " + n.text(), l.pageH(), l.left(), Math.max(l.right(), n.right()),
                            l.text() + " " + n.arrowText(), n.inlineImg()));
                    i++;
                    continue;
                }
            }
            out.add(l);
        }
        return out;
    }

    /** Indexes of page furniture: bare page numbers and lines repeated on many pages (headers/footers). */
    private static Set<Integer> noiseIndexes(List<Line> lines, int pageCount) {
        // Running headers/footers repeat on many pages AND sit at the same height each time.
        // (Option lines such as "(1) A and B only ..." repeat too, but at different heights.)
        Map<String, Map<Integer, Set<Integer>>> spots = new HashMap<>(); // text -> height bucket -> pages
        for (Line l : lines) {
            spots.computeIfAbsent(l.text().toLowerCase(), k -> new HashMap<>())
                    .computeIfAbsent(Math.round(l.top() / 6f), k -> new HashSet<>()).add(l.page());
        }
        int threshold = Math.max(3, pageCount / 2);
        Set<Integer> noise = new HashSet<>();
        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            int bucket = Math.round(l.top() / 6f);
            int samePlace = 0;
            for (int d = -1; d <= 1; d++) {
                Set<Integer> pages = spots.get(l.text().toLowerCase()).get(bucket + d);
                if (pages != null) samePlace += pages.size();
            }
            if (PAGE_NOISE.matcher(l.text()).matches() || samePlace >= threshold) noise.add(i);
        }
        return noise;
    }
}
