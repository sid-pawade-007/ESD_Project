package in.academic.erp.salary.service;

import in.academic.erp.salary.dto.EmployeeProfile;
import in.academic.erp.salary.exception.SalarySlipNotFoundException;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.springframework.stereotype.Service;

@Service
public class SalarySlipService {

    private static final float LEFT = 44;
    private static final float RIGHT = PDRectangle.A4.getWidth() - LEFT;
    private static final float TOP = PDRectangle.A4.getHeight() - 44;
    private static final float BOTTOM = 70;
    private static final float CONTENT_TOP = TOP - 68;
    private static final float CONTINUED_TABLE_TOP = CONTENT_TOP - 17;
    private static final float TABLE_HEADER_HEIGHT = 25;
    private static final float DATE_X = LEFT + 10;
    private static final float PAYMENT_ID_X = LEFT + 88;
    private static final float DESCRIPTION_X = LEFT + 208;
    private static final float AMOUNT_RIGHT = RIGHT - 10;
    private static final float DESCRIPTION_WIDTH = AMOUNT_RIGHT - DESCRIPTION_X - 104;
    private static final float COLUMN_WIDTH = (RIGHT - LEFT) / 2;
    private static final float FIELD_WIDTH = COLUMN_WIDTH - 26;
    private static final float DETAIL_FONT = 10.5f;
    private static final float TABLE_FONT = 9.5f;
    private static final float LINE_HEIGHT = 14;
    private static final float TOTAL_HEIGHT = 37;
    private static final float TOTAL_GAP = 12;
    private static final Color INK = new Color(0x17263A);
    private static final Color SECONDARY = new Color(0x4E6075);
    private static final Color ACCENT = new Color(0x236B73);
    private static final Color RULE = new Color(0xCED7E0);
    private static final Color PANEL = new Color(0xEFF4F7);
    private static final DateTimeFormatter PERIOD_FORMAT = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.ENGLISH);
    private static final Pattern INDIAN_GROUPING = Pattern.compile("(?<=\\d)(?=(?:\\d{2})*\\d{3}$)");

    private final SalaryReadService salaries;

    public SalarySlipService(SalaryReadService salaries) {
        this.salaries = salaries;
    }

    public byte[] generate(String employeeId, int year, int month) {
        var payments = salaries.getHistory(employeeId, year, month, HistorySort.ASC);
        if (payments.isEmpty()) {
            throw new SalarySlipNotFoundException();
        }
        var profile = salaries.getProfile(employeeId);
        var period = YearMonth.of(year, month).format(PERIOD_FORMAT);
        var generated = LocalDate.now();

        try (var document = new PDDocument()) {
            document.getDocumentInformation().setTitle("Academic ERP Monthly Salary Slip");
            var fonts = new SalarySlipFonts(document);
            var details = employeeDetails(profile, fonts);
            float detailsHeight = 14;
            for (var detail : details) {
                detailsHeight += detail.height();
            }
            float firstTableTop = CONTENT_TOP - detailsHeight - 39;

            var rows = new ArrayList<PaymentRow>();
            var total = BigDecimal.ZERO;
            for (var payment : payments) {
                var description = payment.description() == null || payment.description().isBlank()
                        ? "—" : payment.description();
                var amount = new BigDecimal(payment.amount());
                rows.add(new PaymentRow(payment.paymentDate().format(DATE_FORMAT), "#" + payment.id(),
                        fonts.wrap(description, DESCRIPTION_WIDTH, TABLE_FONT, false),
                        currency(amount)));
                total = total.add(amount);
            }
            var layout = new SlipLayout(profile.employeeId(), period, generated, details, detailsHeight,
                    firstTableTop, paginate(rows, firstTableTop), currency(total));
            for (int page = 0; page < layout.pages().size(); page++) {
                drawPage(document, fonts, layout, page);
            }
            var output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        } catch (IOException failure) {
            throw new IllegalStateException("Salary slip PDF generation failed.", failure);
        }
    }

    private static List<DetailRow> employeeDetails(EmployeeProfile profile, SalarySlipFonts fonts) throws IOException {
        return List.of(
                new DetailRow(detail("Employee", profile.firstName() + " " + profile.lastName(), fonts),
                        detail("Employee ID", profile.employeeId(), fonts)),
                new DetailRow(detail("Department", profile.departmentName(), fonts),
                        detail("Designation", profile.title(), fonts)));
    }

    private static Detail detail(String label, String value, SalarySlipFonts fonts) throws IOException {
        return new Detail(label, fonts.wrap(value.isBlank() ? "—" : value, FIELD_WIDTH, DETAIL_FONT, false));
    }

    private static List<List<PaymentRow>> paginate(List<PaymentRow> rows, float firstTableTop) {
        var pages = new ArrayList<List<PaymentRow>>();
        var page = new ArrayList<PaymentRow>();
        float available = firstTableTop - TABLE_HEADER_HEIGHT - BOTTOM;
        for (int index = 0; index < rows.size(); index++) {
            var row = rows.get(index);
            float reserve = index == rows.size() - 1 ? TOTAL_GAP + TOTAL_HEIGHT : 0;
            if (row.height() + reserve > available) {
                pages.add(page);
                page = new ArrayList<>();
                available = CONTINUED_TABLE_TOP - TABLE_HEADER_HEIGHT - BOTTOM;
            }
            page.add(row);
            available -= row.height();
        }
        pages.add(page);
        return pages;
    }

    private static void drawPage(PDDocument document, SalarySlipFonts fonts, SlipLayout layout, int pageIndex)
            throws IOException {
        var page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        try (var content = new PDPageContentStream(document, page)) {
            content.setNonStrokingColor(ACCENT);
            fonts.write(content, "Academic ERP", 12, true, LEFT, TOP);
            content.setNonStrokingColor(INK);
            fonts.write(content, "Monthly Salary Slip", 25, true, LEFT, TOP - 31);
            writeRight(content, fonts, layout.period(), 13, true, RIGHT, TOP);
            content.setNonStrokingColor(SECONDARY);
            writeRight(content, fonts, "Generated " + layout.generated().format(DATE_FORMAT), 9, false, RIGHT, TOP - 17);
            if (pageIndex > 0) {
                writeRight(content, fonts, "Employee ID " + layout.employeeId(), 9, false, RIGHT, TOP - 31);
            }
            rule(content, TOP - 47);

            if (pageIndex == 0) {
                drawEmployeeDetails(content, fonts, layout.details(), layout.detailsHeight());
            }
            var rows = layout.pages().get(pageIndex);
            if (!rows.isEmpty()) {
                float tableTop = pageIndex == 0 ? layout.firstTableTop() : CONTINUED_TABLE_TOP;
                float rowsBottom = drawTable(content, fonts, rows, tableTop);
                if (pageIndex == layout.pages().size() - 1) {
                    drawTotal(content, fonts, layout.total(), rowsBottom - TOTAL_GAP);
                }
            }
            rule(content, 55);
            content.setNonStrokingColor(SECONDARY);
            writeRight(content, fonts, "Page " + (pageIndex + 1) + " of " + layout.pages().size(),
                    9, false, RIGHT, 38);
        }
    }

    private static void drawEmployeeDetails(PDPageContentStream content, SalarySlipFonts fonts,
            List<DetailRow> details, float height) throws IOException {
        fill(content, CONTENT_TOP, height, PANEL);
        float labelY = CONTENT_TOP - 16;
        for (var row : details) {
            drawDetail(content, fonts, row.left(), LEFT + 13, labelY);
            drawDetail(content, fonts, row.right(), LEFT + COLUMN_WIDTH + 13, labelY);
            labelY -= row.height();
        }
    }

    private static void drawDetail(PDPageContentStream content, SalarySlipFonts fonts, Detail detail, float x,
            float labelY) throws IOException {
        content.setNonStrokingColor(SECONDARY);
        fonts.write(content, detail.label(), 9, true, x, labelY);
        content.setNonStrokingColor(INK);
        drawLines(content, fonts, detail.lines(), DETAIL_FONT, x, labelY - 15);
    }

    private static float drawTable(PDPageContentStream content, SalarySlipFonts fonts, List<PaymentRow> rows,
            float top) throws IOException {
        content.setNonStrokingColor(INK);
        fonts.write(content, "Disbursements", 13, true, LEFT, top + 12);
        fill(content, top, TABLE_HEADER_HEIGHT, PANEL);
        content.setNonStrokingColor(SECONDARY);
        float headerY = top - 16;
        fonts.write(content, "Payment date", TABLE_FONT, true, DATE_X, headerY);
        fonts.write(content, "Payment ID", TABLE_FONT, true, PAYMENT_ID_X, headerY);
        fonts.write(content, "Description", TABLE_FONT, true, DESCRIPTION_X, headerY);
        writeRight(content, fonts, "Amount (INR)", TABLE_FONT, true, AMOUNT_RIGHT, headerY);

        content.setNonStrokingColor(INK);
        float rowTop = top - TABLE_HEADER_HEIGHT;
        for (var row : rows) {
            float textY = rowTop - 15;
            fonts.write(content, row.date(), TABLE_FONT, false, DATE_X, textY);
            fonts.write(content, row.id(), TABLE_FONT, false, PAYMENT_ID_X, textY);
            drawLines(content, fonts, row.description(), TABLE_FONT, DESCRIPTION_X, textY);
            writeRight(content, fonts, row.amount(), TABLE_FONT, false, AMOUNT_RIGHT, textY);
            rowTop -= row.height();
            rule(content, rowTop);
        }
        return rowTop;
    }

    private static void drawTotal(PDPageContentStream content, SalarySlipFonts fonts, String total, float top)
            throws IOException {
        fill(content, top, TOTAL_HEIGHT, PANEL);
        content.setNonStrokingColor(INK);
        fonts.write(content, "Total (INR)", 11, true, DATE_X, top - 23);
        writeRight(content, fonts, total, 14, true, AMOUNT_RIGHT, top - 23);
    }

    private static void drawLines(PDPageContentStream content, SalarySlipFonts fonts, List<String> lines,
            float size, float x, float y) throws IOException {
        for (var line : lines) {
            fonts.write(content, line, size, false, x, y);
            y -= LINE_HEIGHT;
        }
    }

    private static void writeRight(PDPageContentStream content, SalarySlipFonts fonts, String text, float size,
            boolean bold, float right, float y) throws IOException {
        fonts.write(content, text, size, bold, right - fonts.width(text, size, bold), y);
    }

    private static void fill(PDPageContentStream content, float top, float height, Color color) throws IOException {
        content.setNonStrokingColor(color);
        content.addRect(LEFT, top - height, RIGHT - LEFT, height);
        content.fill();
    }

    private static void rule(PDPageContentStream content, float y) throws IOException {
        content.setStrokingColor(RULE);
        content.setLineWidth(0.6f);
        content.moveTo(LEFT, y);
        content.lineTo(RIGHT, y);
        content.stroke();
    }

    private static String currency(BigDecimal amount) {
        var parts = amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString().split("\\.", 2);
        return "₹" + INDIAN_GROUPING.matcher(parts[0]).replaceAll(",") + "." + parts[1];
    }

    private record SlipLayout(String employeeId, String period, LocalDate generated, List<DetailRow> details,
            float detailsHeight, float firstTableTop, List<List<PaymentRow>> pages, String total) {
    }

    private record Detail(String label, List<String> lines) {
    }

    private record DetailRow(Detail left, Detail right) {
        float height() {
            return 23 + LINE_HEIGHT * Math.max(left.lines().size(), right.lines().size());
        }
    }

    private record PaymentRow(String date, String id, List<String> description, String amount) {
        float height() {
            return 12 + LINE_HEIGHT * description.size();
        }
    }
}
