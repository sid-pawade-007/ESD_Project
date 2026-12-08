package in.academic.erp.salary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import in.academic.erp.salary.exception.SalarySlipNotFoundException;
import in.academic.erp.salary.service.SalarySlipService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

class SalarySlipIntegrationTest {

    private static final String LONG_WORD = "Supplement".repeat(12);
    private static final String WIDE_WORD = "W".repeat(100) + "End";
    private static final List<String> INDIC_NAMES = List.of("प्रिया शर्मा", "সৌরভ দাস", "નીલ પટેલ");

    private static ConfigurableApplicationContext context;
    private static SalarySlipService slips;

    @BeforeAll
    static void startApplicationWithFixtures() {
        context = new SpringApplicationBuilder(SalaryHistoryApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("smoke")
                .run("--spring.datasource.url=jdbc:h2:mem:salary_slip_integration");
        slips = context.getBean(SalarySlipService.class);
        var jdbc = context.getBean(JdbcTemplate.class);
        jdbc.update("INSERT INTO Departments (department_id, name, capacity) VALUES (1, 'Academic Services', 15)");
        jdbc.update("""
                INSERT INTO Employees (employee_id, first_name, last_name, email, title, department) VALUES
                    ('EMP001', 'José', 'Sample', 'jose.employee@example.com', 'Academic Coordinator', 1),
                    ('EMP002', 'Dev', 'Sample', 'dev.employee@example.com', 'Officer', 1)
                """);
        var payments = IntStream.rangeClosed(1, 55)
                .mapToObj(id -> new Object[]{id, "EMP001", LocalDate.of(2026, 11, 27),
                    new BigDecimal(id == 1 ? "50000.00" : id == 2 ? "75000.00" : "10.01"),
                    switch (id) {
                        case 1 -> LONG_WORD;
                        case 2 -> WIDE_WORD;
                        case 3 -> String.join(" ", INDIC_NAMES);
                        case 4 -> "Before 🧪 after";
                        default -> null;
                    }})
                .toList();
        jdbc.batchUpdate("""
                INSERT INTO Employee_Salary (id, employee_id, payment_date, amount, description) VALUES (?, ?, ?, ?, ?)
                """, payments);
        jdbc.update("""
                INSERT INTO Employee_Salary (id, employee_id, payment_date, amount, description) VALUES
                    (56, 'EMP002', DATE '2026-11-27', 999.99, 'Other employee'),
                    (57, 'EMP001', DATE '2026-12-01', 123.45, 'Other month')
                """);
    }

    @AfterAll
    static void closeApplication() {
        if (context != null) {
            context.close();
        }
    }

    @Test
    void rendersA4PagesWithAllMonthlyItemsAndAnExactTotal() throws Exception {
        try (var document = Loader.loadPDF(slips.generate("EMP001", 2026, 11))) {
            int pages = document.getNumberOfPages();
            assertTrue(pages > 1);
            Set<String> embeddedFonts = new TreeSet<>();
            for (var page : document.getPages()) {
                assertEquals(PDRectangle.A4.getWidth(), page.getMediaBox().getWidth(), 0.01f);
                assertEquals(PDRectangle.A4.getHeight(), page.getMediaBox().getHeight(), 0.01f);
                var resources = page.getResources();
                for (var name : resources.getFontNames()) {
                    var font = resources.getFont(name);
                    assertTrue(font.isEmbedded(), font.getName());
                    embeddedFonts.add(font.getName());
                }
            }
            for (var family : Set.of("NotoSansDevanagari", "NotoSansBengali", "NotoSansGujarati")) {
                assertTrue(embeddedFonts.stream().anyMatch(name -> name.contains(family)), embeddedFonts.toString());
            }

            var stripper = new PDFTextStripper() {
                @Override
                protected void processTextPosition(TextPosition text) {
                    // Allow generous print margins without tying the test to the layout coordinates.
                    float left = text.getXDirAdj();
                    float right = left + text.getWidthDirAdj();
                    float baseline = text.getYDirAdj();
                    assertTrue(left >= 20 && right <= PDRectangle.A4.getWidth() - 20,
                            () -> "Text exceeds the horizontal print area: " + text.getUnicode());
                    assertTrue(baseline - text.getHeightDir() >= 20 && baseline <= PDRectangle.A4.getHeight() - 20,
                            () -> "Text exceeds the vertical print area: " + text.getUnicode());
                    super.processTextPosition(text);
                }
            };
            var text = stripper.getText(document).replaceAll("\\h+", " ");

            assertTrue(text.contains("Academic ERP"));
            assertTrue(text.contains("Monthly Salary Slip"));
            assertTrue(text.contains("November 2026"));
            assertTrue(text.contains("José Sample"));
            assertTrue(text.contains("EMP001"));
            assertTrue(text.contains("Academic Services"));
            assertTrue(text.contains("Academic Coordinator"));
            assertTrue(Pattern.compile("Generated\\s+\\d{2} [A-Z][a-z]{2} \\d{4}").matcher(text).find(), text);
            assertEquals(55, Pattern.compile("27 Nov 2026").matcher(text).results().count());
            assertTrue(text.contains("₹50,000.00"), text);
            assertTrue(text.contains("₹75,000.00"), text);
            assertEquals(53, Pattern.compile("₹10\\.01\\b").matcher(text).results().count());
            var ids = Pattern.compile("#(\\d+)\\b").matcher(text).results()
                    .map(match -> Integer.valueOf(match.group(1))).toList();
            assertEquals(IntStream.rangeClosed(1, 55).boxed().toList(), ids);

            var contentWithoutWhitespace = text.replaceAll("\\s+", "");
            assertTrue(contentWithoutWhitespace.contains(LONG_WORD), text);
            assertTrue(contentWithoutWhitespace.contains(WIDE_WORD), text);
            for (var name : INDIC_NAMES) {
                assertTrue(contentWithoutWhitespace.contains(name.replace(" ", "")), text);
            }
            assertTrue(text.contains("Before ? after"), text);
            assertTrue(Pattern.compile("Total \\(INR\\)\\s+₹1,25,530\\.53\\b").matcher(text).find(), text);
            assertFalse(text.contains("Other employee"));
            assertFalse(text.contains("Other month"));

            var pageStripper = new PDFTextStripper();
            for (int pageNumber = 1; pageNumber <= pages; pageNumber++) {
                pageStripper.setStartPage(pageNumber);
                pageStripper.setEndPage(pageNumber);
                var pageText = pageStripper.getText(document).replaceAll("\\s+", " ");
                assertTrue(pageText.contains("Academic ERP"), pageText);
                assertTrue(pageText.contains("Payment date"), pageText);
                assertTrue(pageText.contains("Payment ID"), pageText);
                assertTrue(pageText.contains("Description"), pageText);
                assertTrue(pageText.contains("Amount (INR)"), pageText);
                assertTrue(pageText.contains("Page " + pageNumber + " of " + pages), pageText);
            }
        }
    }

    @Test
    void rejectsMonthsWithoutPayments() {
        assertThrows(SalarySlipNotFoundException.class, () -> slips.generate("EMP001", 2026, 10));
    }
}
