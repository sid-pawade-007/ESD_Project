package in.academic.erp.salary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import in.academic.erp.salary.security.ErpPrincipal;
import in.academic.erp.salary.security.ErpRole;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.GenericWebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SalaryApiSecurityTest {

    private static final String CALLBACK = "http://localhost:5173/login/oauth2/code/google";
    private static final String USER_ID = "EMP001";
    private static final String ADMIN_ID = "EMP002";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static ConfigurableApplicationContext context;
    private static MockMvc mvc;

    @BeforeAll
    static void startApplicationWithFixtures() {
        context = new SpringApplicationBuilder(SalaryHistoryApplication.class)
                .web(WebApplicationType.SERVLET)
                .contextFactory(webType -> new GenericWebApplicationContext(new MockServletContext()))
                .profiles("smoke")
                .run("--spring.datasource.url=jdbc:h2:mem:salary_api_security",
                        "--GOOGLE_CLIENT_ID=fixture-client-id", "--GOOGLE_CLIENT_SECRET=fixture-client-secret",
                        "--ERP_GOOGLE_REDIRECT_URI=" + CALLBACK);
        mvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
        seedDatabase(context.getBean(JdbcTemplate.class));
    }

    @AfterAll
    static void closeApplication() {
        if (context != null) {
            context.close();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/auth/me", "/api/employee/profile", "/api/employee/salary/history", "/api/admin/employees",
        "/api/employee/salary/slip", "/api/admin/employees/EMP002/salary/slip"
    })
    void unauthenticatedRequestsReturnJson401(String route) throws Exception {
        assertError(mvc.perform(get(route)).andReturn(), 401, route);
    }

    @Test
    void anExpiredSessionCannotReadSalaryHistory() throws Exception {
        var route = "/api/employee/salary/history";
        assertError(mvc.perform(get(route).cookie(new Cookie("JSESSIONID", "expired-session"))
                .with(request -> {
                    request.setRequestedSessionId("expired-session");
                    request.setRequestedSessionIdValid(false);
                    return request;
                })).andReturn(), 401, route);
    }

    @Test
    void configuredGoogleLoginRedirectsWithCodeFlowAndState() throws Exception {
        var response = mvc.perform(get("/oauth2/authorization/google")).andReturn().getResponse();
        assertEquals(302, response.getStatus());
        var location = URI.create(response.getRedirectedUrl());
        var params = UriComponentsBuilder.fromUri(location).build().getQueryParams();

        assertEquals("https", location.getScheme());
        assertEquals("accounts.google.com", location.getHost());
        assertEquals("code", params.getFirst("response_type"));
        assertEquals("fixture-client-id", params.getFirst("client_id"));
        assertEquals(CALLBACK, URLDecoder.decode(params.getFirst("redirect_uri"), StandardCharsets.UTF_8));
        assertFalse(params.getFirst("state").isBlank());
        assertFalse(params.getFirst("nonce").isBlank());
        assertEquals("S256", params.getFirst("code_challenge_method"));
        assertFalse(params.containsKey("client_secret"));
    }

    @Test
    void googleCallbackWithAnInvalidStateCannotCreateAnAuthenticatedSession() throws Exception {
        var start = mvc.perform(get("/oauth2/authorization/google")).andReturn();
        var session = (MockHttpSession) start.getRequest().getSession(false);
        assertNotNull(session);
        var callback = mvc.perform(get("/login/oauth2/code/google").session(session)
                .param("code", "fixture-code").param("state", "invalid-state")).andReturn().getResponse();

        assertEquals(302, callback.getStatus());
        assertTrue(callback.getRedirectedUrl().contains("/login?error"));
        assertError(mvc.perform(get("/api/auth/me").session(session)).andReturn(), 401, "/api/auth/me");
    }

    @Test
    void anUnsolicitedGoogleCallbackCannotLogoutAnExistingSession() throws Exception {
        var user = session(ErpRole.USER);
        var callback = mvc.perform(get("/login/oauth2/code/google").session(user)
                .param("code", "fixture-code").param("state", "unsolicited-state")).andReturn().getResponse();

        assertEquals(302, callback.getStatus());
        assertFalse(user.isInvalid());
        var status = json(mvc.perform(get("/api/auth/me").session(user)).andReturn(), 200);
        assertEquals(USER_ID, status.path("employeeId").asString());
    }

    @Test
    void employeeReadsUseSessionIdentityAndIgnoreClientRoleAndTarget() throws Exception {
        var user = session(ErpRole.USER);
        var profile = json(mvc.perform(get("/api/employee/profile").session(user)
                .param("employeeId", ADMIN_ID).param("role", "ADMIN")).andReturn(), 200);
        assertEquals(USER_ID, profile.path("employeeId").asString());
        assertEquals("Academic Services", profile.path("departmentName").asString());

        var summary = json(mvc.perform(get("/api/employee/salary/summary").session(user)
                .param("year", "2026").param("month", "11").param("employeeId", ADMIN_ID)).andReturn(), 200);
        assertEquals(2, summary.path("monthCount").asInt());
        assertEquals("51250.75", summary.path("monthTotal").asString());
        assertEquals("99750.75", summary.path("yearTotal").asString());
        assertEquals(3L, summary.path("latestPayment").path("id").asLong());

        var historyResult = mvc.perform(get("/api/employee/salary/history").session(user)
                .param("year", "2026").param("month", "11").param("sort", "asc")
                .param("employeeId", ADMIN_ID)).andReturn();
        var history = json(historyResult, 200);
        assertEquals(2, history.size());
        assertEquals(2L, history.path(0).path("id").asLong());
        assertEquals(3L, history.path(1).path("id").asLong());
        assertTrue(historyResult.getResponse().getHeader(HttpHeaders.CACHE_CONTROL).contains("no-store"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/admin/departments", "/api/admin/employees", "/api/admin/employees/EMP002",
        "/api/admin/employees/EMP002/salary/history", "/api/admin/employees/EMP002/salary/slip"
    })
    void userCannotAccessAdminRoutesEvenWithAClientSuppliedRole(String route) throws Exception {
        assertError(mvc.perform(get(route).session(session(ErpRole.USER)).param("role", "ADMIN")
                .header("X-Role", "ADMIN")).andReturn(), 403, route);
    }

    @Test
    void employeeApiHasNoEndpointAcceptingAnotherEmployeesId() throws Exception {
        var route = "/api/employee/EMP002/profile";
        var result = mvc.perform(get(route).session(session(ErpRole.USER))).andReturn();
        int status = result.getResponse().getStatus();
        assertTrue(status == 403 || status == 404);
        assertFalse(result.getResponse().getContentAsString().contains("Fixture Admin"));
    }

    @Test
    void adminUsesAdminRoutes() throws Exception {
        var admin = session(ErpRole.ADMIN);
        var userRoute = "/api/employee/profile";
        assertError(mvc.perform(get(userRoute).session(admin)).andReturn(), 403, userRoute);

        var profile = json(mvc.perform(get("/api/admin/employees/" + USER_ID).session(admin)).andReturn(), 200);
        assertEquals(USER_ID, profile.path("employeeId").asString());
        var history = json(mvc.perform(get("/api/admin/employees/" + ADMIN_ID + "/salary/history")
                .session(admin).param("year", "2026").param("month", "11")).andReturn(), 200);
        assertEquals(1, history.size());
        assertEquals("57000.00", history.path(0).path("amount").asString());
    }

    @Test
    void emptySalaryHistoryAndEmptyMonthsReturnSuccessfulEmptyResponses() throws Exception {
        var adminHistory = json(mvc.perform(get("/api/admin/employees/EMP003/salary/history")
                .session(session(ErpRole.ADMIN))).andReturn(), 200);
        assertTrue(adminHistory.isArray());
        assertTrue(adminHistory.isEmpty());

        var user = session(ErpRole.USER);
        var history = json(mvc.perform(get("/api/employee/salary/history").session(user)
                .param("year", "2026").param("month", "2")).andReturn(), 200);
        assertTrue(history.isArray());
        assertTrue(history.isEmpty());

        var summary = json(mvc.perform(get("/api/employee/salary/summary").session(user)
                .param("year", "2026").param("month", "2")).andReturn(), 200);
        assertEquals(0, summary.path("monthCount").asInt());
        assertEquals("0.00", summary.path("monthTotal").asString());
        assertEquals("99750.75", summary.path("yearTotal").asString());
    }

    @Test
    void adminCanSearchTheDirectoryAndFilterByDepartment() throws Exception {
        var admin = session(ErpRole.ADMIN);
        var departments = json(mvc.perform(get("/api/admin/departments").session(admin)).andReturn(), 200);
        assertEquals(3, departments.size());
        assertEquals("Academic Services", departments.path(0).path("name").asString());
        assertEquals(1, departments.path(0).path("departmentId").asInt());

        var route = "/api/admin/employees";
        var all = json(mvc.perform(get(route).session(admin)).andReturn(), 200);
        assertEquals(3, all.size());
        var fullName = json(mvc.perform(get(route).session(admin).param("q", "aSha saMple")).andReturn(), 200);
        assertEquals(1, fullName.size());
        assertEquals(USER_ID, fullName.path(0).path("employeeId").asString());
        var filtered = json(mvc.perform(get(route).session(admin)
                .param("q", "sample").param("departmentId", "2")).andReturn(), 200);
        assertEquals(1, filtered.size());
        assertEquals(ADMIN_ID, filtered.path(0).path("employeeId").asString());
        var wildcards = json(mvc.perform(get(route).session(admin).param("q", "%")).andReturn(), 200);
        assertEquals(0, wildcards.size());
    }

    @Test
    void bothRolesCanDownloadOnlyTheirAuthorizedMonthlySalarySlips() throws Exception {
        var userRoute = "/api/employee/salary/slip";
        var ownSlip = mvc.perform(get(userRoute).session(session(ErpRole.USER))
                .accept(MediaType.APPLICATION_PDF)
                .param("year", "2026").param("month", "11").param("employeeId", ADMIN_ID)).andReturn();
        assertPdf(ownSlip, USER_ID, ADMIN_ID, "51,250.75");

        var admin = session(ErpRole.ADMIN);
        var adminSlip = mvc.perform(get("/api/admin/employees/" + ADMIN_ID + "/salary/slip").session(admin)
                .accept(MediaType.APPLICATION_PDF)
                .param("year", "2026").param("month", "11")).andReturn();
        assertPdf(adminSlip, ADMIN_ID, USER_ID, "57,000.00");

        var missingSlip = "/api/admin/employees/EMP003/salary/slip";
        assertError(mvc.perform(get(missingSlip).session(admin)
                .param("year", "2026").param("month", "11")).andReturn(), 404, missingSlip);
        assertError(mvc.perform(get(userRoute).session(session(ErpRole.USER))
                .param("year", "2026").param("month", "2")).andReturn(), 404, userRoute);
    }

    @ParameterizedTest
    @CsvSource({
        "year=2026&month=2, 404",
        "year=2026&month=13, 400",
        "year=2026, 400",
        "year=invalid&month=11, 400"
    })
    void slipRequestAcceptingPdfStillReturnsJsonErrors(String query, int expectedStatus) throws Exception {
        var route = "/api/employee/salary/slip";
        var result = mvc.perform(get(route + "?" + query).session(session(ErpRole.USER))
                .accept(MediaType.APPLICATION_PDF)).andReturn();
        assertError(result, expectedStatus, route);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/api/employee/salary/summary?year=2026",
        "/api/employee/salary/summary?year=invalid&month=11",
        "/api/employee/salary/history?month=11",
        "/api/employee/salary/history?year=2026&month=13",
        "/api/employee/salary/history?year=999",
        "/api/employee/salary/history?sort=sideways",
        "/api/employee/salary/slip?month=11",
        "/api/employee/salary/slip?year=2026&month=13"
    })
    void invalidUserInputsReturnJson400(String uri) throws Exception {
        var route = URI.create(uri).getPath();
        assertError(mvc.perform(get(uri).session(session(ErpRole.USER))).andReturn(), 400, route);
    }

    @Test
    void invalidAdminInputsAndMissingEmployeesHaveDistinctStatuses() throws Exception {
        var admin = session(ErpRole.ADMIN);
        var directory = "/api/admin/employees";
        var malformedId = directory + "/too_long_to_be_a_registered_employee";
        var missingId = directory + "/EMP404/salary/history";
        assertError(mvc.perform(get(malformedId).session(admin)).andReturn(), 400, malformedId);
        assertError(mvc.perform(get(directory).session(admin).param("departmentId", "-1")).andReturn(), 400, directory);
        assertError(mvc.perform(get(missingId).session(admin)).andReturn(), 404, missingId);
    }

    @Test
    void statusReturnsTheSessionIdentityAndLogoutRequiresItsCsrfToken() throws Exception {
        var admin = session(ErpRole.ADMIN);
        var status = json(mvc.perform(get("/api/auth/me").session(admin)).andReturn(), 200);
        assertEquals("ADMIN", status.path("role").asString());
        assertEquals(ADMIN_ID, status.path("employeeId").asString());
        assertEquals("Fixture Admin", status.path("displayName").asString());
        var csrf = status.path("csrf");
        var headerName = csrf.path("headerName").asString();
        var token = csrf.path("token").asString();
        assertFalse(headerName.isBlank());
        assertFalse(token.isBlank());

        var route = "/api/auth/logout";
        assertError(mvc.perform(post(route).session(admin)).andReturn(), 403, route);
        var sessionId = admin.getId();
        var logout = mvc.perform(post(route).session(admin).header(headerName, token)).andReturn();
        assertEquals(204, logout.getResponse().getStatus());
        assertTrue(admin.isInvalid());
        assertError(mvc.perform(get("/api/auth/me").cookie(new Cookie("JSESSIONID", sessionId))).andReturn(),
                401, "/api/auth/me");
    }

    @Test
    void authenticationStatusReportsTheUsersOwnRole() throws Exception {
        var result = mvc.perform(get("/api/auth/me").session(session(ErpRole.USER))
                .param("employeeId", ADMIN_ID).param("role", "ADMIN")).andReturn();
        var status = json(result, 200);
        assertEquals("USER", status.path("role").asString());
        assertEquals(USER_ID, status.path("employeeId").asString());
    }

    @Test
    void arbitraryOriginsReceiveNoPermissionToReadSalaryApi() throws Exception {
        var result = mvc.perform(options("/api/employee/salary/history")
                .header(HttpHeaders.ORIGIN, "https://external.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")).andReturn();
        assertNull(result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    private static MockHttpSession session(ErpRole role) {
        // Insert the same application principal that a successful Google callback would store.
        var issuedAt = Instant.now();
        var token = new OidcIdToken("fixture-token", issuedAt, issuedAt.plusSeconds(300), Map.of("sub", role.name()));
        var oidcUser = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), token);
        var principal = role == ErpRole.ADMIN
                ? new ErpPrincipal(oidcUser, ADMIN_ID, "Fixture Admin", role)
                : new ErpPrincipal(oidcUser, USER_ID, "Fixture User", role);
        var securityContext = SecurityContextHolder.createEmptyContext();
        securityContext.setAuthentication(new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google"));
        var session = new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, securityContext);
        return session;
    }

    private static JsonNode json(MvcResult result, int expectedStatus) throws Exception {
        var response = result.getResponse();
        var body = response.getContentAsString();
        assertEquals(expectedStatus, response.getStatus(), body);
        assertNotNull(response.getContentType());
        assertTrue(response.getContentType().startsWith("application/json"));
        return JSON.readTree(body);
    }

    private static void assertError(MvcResult result, int expectedStatus, String path) throws Exception {
        var error = json(result, expectedStatus);
        assertEquals(expectedStatus, error.path("status").asInt());
        assertEquals(path, error.path("path").asString());
        assertFalse(error.path("error").asString().isBlank());
        assertFalse(error.path("message").asString().isBlank());
        assertFalse(error.path("timestamp").asString().isBlank());
    }

    private static void assertPdf(MvcResult result, String employeeId, String excludedEmployeeId, String total)
            throws IOException {
        var response = result.getResponse();
        assertEquals(200, response.getStatus());
        assertEquals("application/pdf", response.getContentType());
        var contentDisposition = response.getHeader(HttpHeaders.CONTENT_DISPOSITION);
        assertTrue(contentDisposition.startsWith("attachment"));
        assertTrue(contentDisposition.contains("Salary_Slip_" + employeeId + "_2026_11.pdf"));
        assertTrue(response.getHeader(HttpHeaders.CACHE_CONTROL).contains("no-store"));
        try (var document = Loader.loadPDF(response.getContentAsByteArray())) {
            var text = new PDFTextStripper().getText(document);
            assertTrue(text.contains(employeeId), text);
            assertFalse(text.contains(excludedEmployeeId), text);
            assertTrue(Pattern.compile("Total \\(INR\\)\\s+₹\\s*" + Pattern.quote(total) + "\\b")
                    .matcher(text).find(), text);
        }
    }

    private static void seedDatabase(JdbcTemplate jdbc) {
        jdbc.update("""
                INSERT INTO Departments (department_id, name, capacity) VALUES
                    (1, 'Academic Services', 15), (2, 'Human Resources', 10), (3, 'Library Services', 8)
                """);
        jdbc.update("""
                INSERT INTO Employees (employee_id, first_name, last_name, email, title, department) VALUES
                    ('EMP001', 'Asha', 'Sample', 'asha.employee@example.com', 'Academic Coordinator', 1),
                    ('EMP002', 'Dev', 'Sample', 'dev.admin@example.com', 'HR Officer', 2),
                    ('EMP003', 'Meera', 'Example', 'meera.employee@example.com', 'Library Assistant', 3)
                """);
        jdbc.update("""
                INSERT INTO Employee_Salary (id, employee_id, payment_date, amount, description) VALUES
                    (1, 'EMP001', DATE '2026-01-30', 48500.00, 'January disbursement'),
                    (2, 'EMP001', DATE '2026-11-27', 50000.00, 'November disbursement'),
                    (3, 'EMP001', DATE '2026-11-27', 1250.75, 'Supplemental disbursement'),
                    (4, 'EMP002', DATE '2026-11-27', 57000.00, 'November disbursement')
                """);
    }
}
