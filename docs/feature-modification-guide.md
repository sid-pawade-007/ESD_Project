# Feature modification guide

These are viva exercises. The repository implements the existing use case 4.3. Each exercise names the first file to open, the downstream changes and the tests that would prove the new behavior. Java paths start under `backend/src/main/java/in/academic/erp/salary/`. The [codebase walkthrough](codebase-guide.md) links the files.

For a data change, plan two paths. Update the canonical SQL for a fresh schema. For an installed schema, prepare an explicit, separately approved migration and verify it against representative data in isolation. The application uses Hibernate validation. It does not migrate schemas at startup. Verify the SQL metadata with the project's read-only checker and preserve demo employees, Google mappings and salary rows.

## 1. Add an optional employee phone number

1. **SQL and entity** · Add nullable `phone_number VARCHAR(30)` to Employees in `database/create_academic_erp.sql` and to the expected columns in `scripts/verify-mysql-schema.sh`. Apply a controlled `ALTER TABLE` to existing databases. Leave existing values nullable. Change `insert_academic_erp.sql` only to add a synthetic example. In `entity/Employee.java`, map `phoneNumber` with `@Column(name = "phone_number", length = 30)` and add a getter.
2. **Repository, service and DTO** · For a field approved for both role views, add it to `dto/EmployeeProfile.java`. Populate it in `SalaryReadService.getProfile` and add the matching argument to the JPQL constructor in `EmployeeRepository.searchDirectory`. Decide whether directory responses should expose the field at all. A profile-only field would require a separate directory DTO or a deliberately limited projection.
3. **HTTP and React** · Profile routes already return the profile DTO. Update `components/ui.jsx` in `ProfileDetails` to display the field with an empty-value fallback. The Axios profile calls already return the body.
4. **Tests** · Check old rows with NULL and synthetic populated rows. Update profile JSON assertions, the directory projection test and the React profile fixture. Validate the native schema.

   **Reuse as-is** · Route permissions, salary queries and slip rendering. The PDF lists selected profile fields explicitly.

## 2. Add a minimum-amount history filter

1. **Request** · Define optional `minAmount` and its exact decimal contract in `controller/HistoryQuery.java`. Reject malformed or unsupported precision and scale with `400`. Forward the validated value from `EmployeeController.history` and `AdminController.history`.
2. **Service and repository** · Keep `SalaryReadService.getHistory`'s existing callers working. Route the filtered request through a repository query that always includes `employeeId`, conditionally applies the period and compares `amount >= minAmount`. Keep the unfiltered entry point for `SalarySlipService.generate` so the slip includes every disbursement in the month.
3. **Frontend** · Add the field to `SalaryHistorySection` in `components/salary.jsx`. Apply and reset it with the other filters. Pass it in the existing parameter object through `api.employeeHistory` and `api.adminHistory`.
4. **Tests** · Verify boundary paise, invalid input, no matches and both role scopes. Confirm the filter changes displayed counts and totals without changing salary summaries or slips.

   **Reuse as-is** · SQL, entities, response DTOs, authorization configuration and the generic Axios transport. The stored `amount` column already supplies the filter.

## 3. Search existing salary descriptions

1. **Request and UI** · Add an optional, bounded `description` search term to `HistoryQuery`. Forward it through both history controllers. Add the input to the shared `SalaryHistorySection` and pass it in the existing Axios query parameters.
2. **Query** · Add a description predicate to a scoped repository query, composed with employee and date conditions. Normalize and escape the literal term in the service. Follow the approach used by `EmployeeDirectoryService.searchEmployees` for `%`, `_` and `!`, with bind parameters and an explicit `ESCAPE` clause. A NULL description cannot match a supplied term.
3. **Tests** · Check case handling, blank input, literals containing wildcards, NULL descriptions, combined periods and ID scoping. Check that the UI totals the returned rows. Verify that summaries and PDFs keep reading all payments for their selected period.

   **Reuse as-is** · SQL and entity mappings because `SalaryDisbursement.description` already exists, as well as response DTOs, role rules and the generic client. Consider an index only after measuring the chosen search on representative data.

## 4. Change the salary slip layout

1. **Renderer** · Open `service/SalarySlipService.java`. Adjust `drawPage`, `drawEmployeeDetails`, `drawTable` or `drawTotal` depending on the layout change. Keep `paginate`, row heights and margins consistent. For text wrapping or font coverage, check `SalarySlipFonts.wrap`, `width` and `write`.
2. **Tests** · Extend `SalarySlipIntegrationTest` with a long description, multiple payments and a continuation page. Parse text, total and page size, then render and review the pages. Check the attachment contract in `SalaryApiSecurityTest`.

   **Reuse as-is** · SQL, entities, repositories, DTOs, `SalaryReadService`, role rules, `SalarySlipController`, Axios downloads and React controls when only the appearance changes.

## 5. Add a read-only REST endpoint

1. **Contract** · As an example, add an ADMIN summary at `GET /api/admin/employees/{employeeId}/salary/summary?year=2026&month=11`. Name the role, required parameters, success type and expected `4xx` responses in the API documentation.
2. **Controller and service** · Add a method to `AdminController` with `EMPLOYEE_ID_PATTERN` and typed `year` and `month`. Call the existing `SalaryReadService.getSummary` and return `SalarySummary`. The current ADMIN GET route family in `SecurityConfig` already covers the proposed path. A new route outside that family would need an explicit rule.
3. **Consumer and tests** · If the endpoint has a portal screen, add `api.adminSummary` using the existing employee path and bind the caller with `useResource`. Add tests for ADMIN success, USER and signed-out rejection, invalid period and missing employee, plus a React happy and error path when it is displayed.

   **Reuse as-is** · SQL, entities, repositories, calculation and DTOs for this example. A backend-only API requires no React changes.

## 6. Add a new user role

1. **Permissions** · Define the role first. For example, an AUDITOR with access only to a designated read-only reporting route needs its own route family, identity assignment criteria and explicit access tests.
2. **Backend security** · Extend `security/ErpRole.java`. Update the allowlist assignment in `GoogleOidcUserService.resolveIdentity` after employee matching, with clear precedence for overlapping configuration and corresponding README settings. `ErpPrincipal` derives the Spring authority from the enum. Update `SecurityConfig` for the new endpoints, role-appropriate success redirect, session status and logout. If you want the backend-only fallback route, update `AuthController.dashboard` too.
3. **Feature and UI** · Add only the required controller reads. Reuse salary services, repositories and DTOs where their data matches the role's permissions. In `App.jsx`, extend the dashboard and navigation selection, define a guarded route and connect its authorized Axios calls. Revisit both existing role paths so the new role cannot fall through to the employee view.
4. **Tests** · Verify role assignment, correct routes, denial of ADMIN/USER access to auditor-only APIs, denial of auditor access to existing role APIs, session status and CSRF logout.

   **Reuse as-is** · Database and JPA mappings if the new role comes from trusted server configuration and only reads existing data. Shared response shapes can stay when they expose exactly the authorized fields.

## 7. Change a SQL column

1. **Example** · Widen `Employees.title` from `VARCHAR(100)` to `VARCHAR(150)`. Update `create_academic_erp.sql`, and update the expected type in `verify-mysql-schema.sh`. Plan the equivalent `ALTER TABLE` for installed copies. The existing insert fixtures can still load.
2. **JPA and consumers** · Update `@Column(length = 150)` in `Employee.java`. Preserve the same JSON field and String type. Review `ProfileDetails` wrapping and the PDF title field rendered by `SalarySlipService.employeeDetails`.
3. **Tests** · Verify the new length in MySQL metadata, run application startup with Hibernate validation and test a full-length synthetic title through the profile and PDF paths.

   **Reuse as-is** · Repositories, services, DTO names, controllers, Axios calls and security when the column name, Java type and API meaning stay the same. A column rename or type change needs a separate mapping and compatibility review.

## 8. Modify the annual salary rule

1. **Business definition** · For an approved fiscal-year requirement, decide whether the year label refers to its starting or ending year. Specify both inclusive dates, how totals are labelled and how the upper supported year is validated.
2. **Service and DTO** · Modify the annual interval in `SalaryReadService.getSummary` and use a suitable range helper near `SalaryPeriod`. Keep the monthly and history calendar bounds. `SalaryDisbursementRepository.summarize` already accepts first and last dates. If the response needs fiscal-year start and end fields, extend `SalarySummary` and document the contract.
3. **Frontend and tests** · Change the annual label in `EmployeeDashboard` in `employee.jsx` and use any new response fields. Add service tests for both fiscal boundaries, the highest supported year and multiple transactions. Check the updated label and original monthly details in `App.test.jsx`.

   **Reuse as-is** · SQL and entity mappings since the rule still derives from `payment_date` and `amount`. Reuse the existing controller and security if the endpoint and period parameters remain the same. Axios can keep returning the response body.

## 9. Change the inactivity timeout

1. **Configuration** · Change `server.servlet.session.timeout` in `backend/src/main/resources/application.yml`. Restart Spring Boot to apply it. Update the API, architecture and demo guides so they give the same duration.
2. **Tests** · Run a short timeout in a separate embedded Tomcat test configuration and verify a real test session expires and the protected API returns `401`. Confirm the React expiry prompt using the existing unauthorized response test. The MockMvc expired-cookie case is useful for the response but does not measure elapsed time.

   **Reuse as-is** · SQL, entities, repositories, services, DTOs and controllers. Spring session configuration supplies the behavior, and the existing Axios `401` interceptor already drives the UI.

## 10. Add a validation rule

1. **Request** · To reduce the allowed directory search length to 100 characters, update `@Size(max = 254)` on `q` in `AdminController.employees`. The MVC advice already converts validation failures to `400`. Describe the new limit in the API reference.
2. **Frontend** · Match `maxLength` in `admin/EmployeeDirectory.jsx` to the server rule for helpful feedback. The backend rule still applies to a direct HTTP call.
3. **Tests** · Add exact-boundary and over-limit requests to `SalaryApiSecurityTest`, run the existing directory integration checks, and add a field-length assertion in `App.test.jsx` if the new limit is part of the UI contract.

   **Reuse as-is** · SQL, JPA entities, repository queries, directory service, response DTO and Axios parameter handling. The spelling and uniqueness rules for stored emails are separate from the allowed length of a search term.

## 11. Add a React page

1. **Page and route** · For an employee annual-summary view, add a component under `frontend/src/`, use existing `Panel` and `Status`, and register it under the USER `RoleRoute` in `App.jsx`. Add a navigation link to `employeeLinks`.
2. **Data and tests** · For this example, load the selected year's summary through `api.employeeSummary` with a valid month. Display `yearTotal` and the selected year. Use `useResource` for loading, error and retry states. Add role, navigation, summary and expired session tests in `App.test.jsx`.

   **Reuse as-is** · SQL, entities, repositories, services, DTOs, controllers, Axios and backend role rules when the new page reads an existing authorized endpoint. A new endpoint requires its own access review as in exercise 5.

## 12. Change the dashboard layout

1. **Presentation** · For the USER overview, edit the JSX in `EmployeeDashboard` and the `.summary-grid`, `.summary-card` or `.overview-grid` rules in `index.css`. For the ADMIN overview, start in `admin/AdminDashboard.jsx` and `admin/admin.css`. Preserve labels and focus order through the responsive layout.
2. **Tests** · Run `npm test` and `npm run build` in `frontend/`. Check narrow and wide screens, keyboard navigation, loading and error views, and the controls for a month with no payments. Update assertions only when the user-facing behavior intentionally changes.

   **Reuse as-is** · Backend, SQL, role rules, Axios and data-loading hooks for a presentation change.
