package in.academic.erp.salary.service;

import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.documentinterchange.markedcontent.PDPropertyList;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

final class SalarySlipFonts {

    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private static final Pattern WHITESPACE = Pattern.compile("[\\p{Cc}\\p{Z}\\s]+");
    private static final COSName SPAN = COSName.getPDFName("Span");

    private final PDDocument document;
    private final PDType0Font regular;
    private final PDType0Font bold;
    private final Map<Character.UnicodeScript, PDType0Font> scriptFonts = new EnumMap<>(Character.UnicodeScript.class);

    SalarySlipFonts(PDDocument document) throws IOException {
        this.document = document;
        regular = load("NotoSans-Regular.ttf");
        bold = load("NotoSans-Bold.ttf");
    }

    float width(String text, float size, boolean useBold) throws IOException {
        float width = 0;
        for (var run : runs(normalize(text), useBold)) {
            width += run.font().getStringWidth(run.text()) * size / 1000;
        }
        return width;
    }

    List<String> wrap(String text, float maxWidth, float size, boolean useBold) throws IOException {
        var lines = new ArrayList<String>();
        var line = "";
        for (var word : normalize(text).split(" ")) {
            var candidate = line.isEmpty() ? word : line + " " + word;
            if (width(candidate, size, useBold) <= maxWidth) {
                line = candidate;
                continue;
            }

            if (!line.isEmpty()) {
                lines.add(line);
            }
            line = word;
            if (width(word, size, useBold) > maxWidth) {
                line = wrapLongWord(word, maxWidth, size, useBold, lines);
            }
        }
        lines.add(line);
        return lines;
    }

    private String wrapLongWord(String word, float maxWidth, float size, boolean useBold, List<String> lines)
            throws IOException {
        var clusters = GRAPHEME.matcher(word);
        var line = "";
        while (clusters.find()) {
            var cluster = clusters.group();
            if (!line.isEmpty() && width(line + cluster, size, useBold) > maxWidth) {
                lines.add(line);
                line = "";
            }
            line += cluster;
        }
        return line;
    }

    void write(PDPageContentStream content, String text, float size, boolean useBold, float x, float y)
            throws IOException {
        var runs = runs(normalize(text), useBold);
        if (runs.isEmpty()) {
            return;
        }
        content.beginText();
        content.newLineAtOffset(x, y);
        for (var run : runs) {
            var shapedScript = run.font() != regular && run.font() != bold;
            if (shapedScript) {
                // Preserve the logical text when shaping reorders characters or replaces them with a ligature.
                var properties = new COSDictionary();
                properties.setString(COSName.ACTUAL_TEXT, run.text());
                content.beginMarkedContent(SPAN, PDPropertyList.create(properties));
            }
            content.setFont(run.font(), size);
            content.showText(run.text());
            if (shapedScript) {
                content.endMarkedContent();
            }
        }
        content.endText();
    }

    private List<FontRun> runs(String text, boolean useBold) throws IOException {
        var runs = new ArrayList<FontRun>();
        var base = useBold ? bold : regular;
        var currentFont = base;
        var buffer = new StringBuilder();
        var clusters = GRAPHEME.matcher(text);
        while (clusters.find()) {
            var cluster = clusters.group();
            var font = cluster.equals(" ") ? currentFont : scriptFont(Character.UnicodeScript.of(cluster.codePointAt(0)), base);
            if (!supports(font, cluster)) {
                if (font == base || !supports(base, cluster)) {
                    cluster = "?";
                }
                font = base;
            }
            if (font != currentFont && !buffer.isEmpty()) {
                runs.add(new FontRun(currentFont, buffer.toString()));
                buffer.setLength(0);
            }
            buffer.append(cluster);
            currentFont = font;
        }
        if (!buffer.isEmpty()) {
            runs.add(new FontRun(currentFont, buffer.toString()));
        }
        return runs;
    }

    private PDType0Font scriptFont(Character.UnicodeScript script, PDType0Font base) throws IOException {
        var resource = switch (script) {
            case DEVANAGARI -> "NotoSansDevanagari-Regular.ttf";
            case BENGALI -> "NotoSansBengali-Regular.ttf";
            case GUJARATI -> "NotoSansGujarati-Regular.ttf";
            default -> null;
        };
        if (resource == null) {
            return base;
        }
        var font = scriptFonts.get(script);
        if (font == null) {
            font = load(resource);
            scriptFonts.put(script, font);
        }
        return font;
    }

    private PDType0Font load(String resource) throws IOException {
        try (var stream = SalarySlipFonts.class.getResourceAsStream("/fonts/" + resource)) {
            if (stream == null) {
                throw new IOException("Missing salary slip font: " + resource);
            }
            return PDType0Font.load(document, stream);
        }
    }

    private static boolean supports(PDType0Font font, String text) throws IOException {
        try {
            font.encode(text);
            return true;
        } catch (IllegalArgumentException unsupportedCharacter) {
            return false;
        }
    }

    private static String normalize(String text) {
        return WHITESPACE.matcher(Normalizer.normalize(text, Normalizer.Form.NFC)).replaceAll(" ").strip();
    }

    private record FontRun(PDType0Font font, String text) {
    }
}
