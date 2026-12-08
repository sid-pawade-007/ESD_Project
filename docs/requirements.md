# Academic ERP · Employee View Salary History

Initial design for roll number **MT2026097**, approved for implementation.

## 1. Verified assignment and course requirements

The allocation assigns **4.3** to MT2026097. The use-case catalog titles it **Employee View Salary History**, under **4) Human Resources**. [Allocation, p. 1](../ESD_Project_UseCase_Allocation.pdf) · [Use-case catalog, p. 3](../Academic%20ERP%20Project%20Usecases.pdf)

> Ask the employee to login and then display the salary, the history of salary disbursements, also allow them to download the salary slip of a particular month.

| Official deliverable | Weight | What will be evaluated |
| --- | ---: | --- |
| Software | 40% | Web UI and backend following the design covered in class, genuine Google OAuth with separate Admin and Normal User accounts, normal and exception flows, validation and handling expected errors without HTTP 500 |
| Database design | 20% | One PDF with a relevant conceptual class diagram, logical object–relational mapping, and implementation design using create, alter and insert scripts |
| Individual demonstration | 40% | Normal and exception workflows, both Google login roles, and the ability to identify the files and layers affected by a feature change |

The deliverables are assessed in an individual viva. [Course deliverables, p. 1](../CSE513B_ESD_Project_Deliverables.pdf)

Scope is use case 4.3 and the read-only screens and endpoints necessary to demonstrate ADMIN authorization. Department CRUD (4.1), employee CRUD (4.2), salary modification and disbursement (4.4), and the separate faculty salary history (3.5) are outside this project. [Use-case catalog, pp. 2–3](../Academic%20ERP%20Project%20Usecases.pdf)

## 2. Functional and non-functional requirements

| Area | Agreed brief or course requirement |
| --- | --- |
| Sign-in | Genuine Google OAuth through Spring Security. Match verified identity to a registered employee and assign the role on the server. Support logout and separate account demonstrations. |
| Employee | View ID, full name, department and designation. View a selected month's total and count, selected year's total, and the latest disbursement and date. Salary data comes from MySQL. |
| History | Show each ID, date, amount and description. Support month and year filters, date sort, reset, row details, and loading, error and empty states. Scope all employee reads to the signed-in employee. |
| Slips | Download a selected month's printable A4 PDF with the Academic ERP header, employee details, period, itemized disbursements, total and generation date. Enforce authorization before data access and PDF generation. |
| Administrator | Provide role-specific navigation, an employee directory searchable by name, ID or email and filterable by department, and selected employee history and monthly downloads. The exact admin read scope is proposed in section 4. |
| Security and privacy | Keep secrets on the server. Protect sessions and logout, scope reads at the backend, use parameterized queries, and keep salary values, tokens and credentials out of logs. Render consistent errors with safe messages. |
| Usability and accessibility | Use a light, responsive university dashboard, keyboard-accessible controls, accessible field labels, INR formatting, date formatting and responsive tables. |
| Maintainability and resources | Use a single Spring Boot application, a small React UI, and local MySQL. Prefer conventional layers, explicit DTOs, configuration documented in the README, and repeatable builds and tests suitable for the inspected 8 GB-class laptop. |

## 3. Verified database model

| UML table | Exact columns | Java entity |
| --- | --- | --- |
| `Departments` | `department_id` PK, `name`, `capacity` | `Department` |
| `Employees` | `employee_id` PK, `first_name`, `last_name`, `email` UNIQUE NOT NULL, `title`, `photograph_path`, `department` FK to `Departments.department_id` | `Employee` |
| `Employee_Salary` | `id` PK, `employee_id` FK to `Employees.employee_id`, `payment_date`, `amount`, `description` | `SalaryDisbursement` |

The design uses **one department → zero or more employees** and **one employee → zero or more disbursements**. Each child has one required parent as specified by the brief. JPA can represent both associations with `@ManyToOne` and explicit `@JoinColumn` names on the child. Parent-side JPA collections can be omitted because the application reads employees and disbursements through scoped repository queries. This preserves the relationships while keeping entity loading straightforward. The UI's designation is the existing `title` field. [Supplied Academic ERP UML](../ESD_Project_UML.jpg)

Proposed physical choices include a string employee key such as `EMP001` with the same type in the salary FK, numeric department and disbursement keys, `DATE` / `LocalDate`, and positive `DECIMAL(12,2)` / `BigDecimal` amounts. A composite index on `(employee_id, payment_date, id)` supports ordered history and period reads. Index the department FK and enforce unique, consistently normalized employee emails. Keep photograph paths and descriptions optional and preserve multiple payments including payments on the same date. Exact lengths and remaining constraints belong in the logical and implementation design. MySQL supports enforced `CHECK` constraints for positive stored amounts. [MySQL 8.4 CHECK constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-check-constraints.html)

SQL order is **create → alter → insert**. Create the three InnoDB tables first, add named constraints and indexes next, then insert synthetic rows in parent-to-child order. Application startup will use Hibernate schema validation. The application database account only needs read access to these tables.

## 4. Minimal RBAC and authentication

| Identity | Server decision | Allowed data |
| --- | --- | --- |
| No session, expired session, or rejected Google identity | Deny salary APIs. A rejected callback directs the browser to a generic sign-in failure screen. | None |
| Verified Google identity matched to an employee | Assign USER when the email is outside the administrator allowlist. | Their own profile, summary, history and monthly slips |
| Verified Google identity matched to an employee and the server's `ERP_ADMIN_EMAILS` allowlist | Assign ADMIN and direct to the admin dashboard. | Read-only employee directory, profiles, histories and monthly slips |

Use Google OAuth 2.0 authorization code login with OpenID Connect. Spring Security validates the provider response. The application checks `email_verified` and matches the normalized email to `Employees.email`. For the schema-preserving demo, use Gmail or Google Workspace identities for which Google is authoritative over the address. Roles come from the employee record and server configuration. Employee queries take the employee ID from the server-created principal. Only admin routes accept a target employee ID, and backend role checks run before calling the salary service.

Google recommends `sub` as the stable Google account identifier. In this proposal the principal can retain it for the session, while login eligibility is checked by the employee email on each fresh login. This keeps the original schema and assumes managed, stable demo accounts. If employee email addresses can be reassigned, approve persistent account linking by Google subject before using this design with real employee data. [Google OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect) · [Google guidance on authoritative email claims](https://developers.google.com/identity/gsi/web/guides/verify-google-id-token)

Use a server-side session with session ID rotation on login, idle timeout, and an `HttpOnly`, `SameSite=Lax` cookie. Set `Secure` under HTTPS and use a localhost development profile. Keep Spring Security's OAuth state and CSRF checks. React obtains the session's CSRF token for POST logout, after which Spring invalidates the session. Salary responses use `Cache-Control: no-store`. The browser uses one origin, with Vite proxying API, OAuth initiation, and callback paths during development. A proposed local callback is `http://localhost:5173/login/oauth2/code/google`. Register the exact browser-visible callback in Google Cloud and keep the client ID and secret in backend environment variables. [Google redirect URI requirements](https://developers.google.com/identity/openid-connect/openid-connect)

## 5. Gaps and inconsistencies

- The brief names `ESD_Project_UML.webp`. The supplied image is `ESD_Project_UML.jpg`. The allocation, use-case catalog, and deliverables agree on the assigned work. [UML](../ESD_Project_UML.jpg) · [Allocation](../ESD_Project_UseCase_Allocation.pdf) · [Use-case catalog](../Academic%20ERP%20Project%20Usecases.pdf) · [Deliverables](../CSE513B_ESD_Project_Deliverables.pdf)
- The problem statement says to display “the salary.” The diagram records disbursement dates and amounts. The dashboard labels the values as disbursed. A November slip includes payments dated in November, including a late payment for an earlier month if it was paid in November. The diagram has no separate contractual salary, payroll month, pay components, tax fields or historical snapshot of employee profile details. The slip uses the employee details available at download time. [Use-case catalog, p. 3](../Academic%20ERP%20Project%20Usecases.pdf) · [UML](../ESD_Project_UML.jpg)
- The UML supplies names and key relationships. Most data types, lengths, nullability rules, currency, adjustment policy and indexes are design decisions. The deliverables prescribe both roles but leave admin permissions and role storage open. [UML](../ESD_Project_UML.jpg) · [Deliverables, p. 1](../CSE513B_ESD_Project_Deliverables.pdf)
- The course sheet refers to the design and SQL practices covered in class. The workspace contains the four references and leaves any additional classroom conventions to be confirmed. [Deliverables, p. 1](../CSE513B_ESD_Project_Deliverables.pdf)

## 6. Proposed backend architecture

**Browser → Controller → Service → Repository → MySQL.** Spring Security first decides who is calling and which routes they may use. Controllers translate HTTP requests into service calls. Services decide which employee to read and which records fall in a period. Repositories retrieve those records. Mappers convert results to DTOs for JSON, or the slip service sends the records to the PDF generator.

Use Java 21, Spring Boot 4.0.x with Maven Wrapper, Spring Web, Spring Data JPA/Hibernate, Spring Security with OAuth2 client, Jakarta Bean Validation, and the MySQL driver. Use constructor injection and Boot-managed versions where available. PDFBox 3.x is the proposed PDF library, with paginated A4 output and embedded font coverage tested for supported text. The database design PDF is a separate submission artifact. [Spring Boot 4.0 system requirements](https://docs.spring.io/spring-boot/4.0/system-requirements.html) · [Apache PDFBox 3.x](https://pdfbox.apache.org/3.0/getting-started.html)

| Planned packages | Responsibility |
| --- | --- |
| `controller`, `dto`, `mapper` | HTTP inputs, validation, role-appropriate response shapes, and explicit mapping |
| `service`, `util` | Profile and salary reads, ownership, date ranges, exact-decimal sums and PDF formatting |
| `repository`, `entity` | Parameterized JPA reads and mappings to the three verified tables |
| `security`, `config` | Google identity verification, application roles, sessions, CSRF, and environment-backed settings |
| `exception` | A shared API error shape from controller advice and from security handlers for failures before controllers run |

The monthly total and count include every disbursement in the selected month. The annual total uses the selected calendar year. Latest means the most recent payment date across the employee's records, with ID breaking date ties. No payments gives zero totals and a missing latest payment. Monetary JSON values are decimal strings for a precise API contract. React formats them for display and leaves calculations to the backend. The PDF uses the same month rules as the dashboard and is generated only after authorization and a successful monthly lookup. It includes the selected period, employee name, ID, department and designation, each disbursement, total, and generation date.

## 7. Proposed frontend architecture

Use React with JavaScript, Vite, React Router, Axios, and CSS. Shared UI consists of a role-aware layout, filter form, history table, download button, and loading, empty and error states. Auth state is initialized from `/api/auth/me`. React route guards select the appropriate dashboard and guard navigation. Spring independently authorizes every salary request.

| Browser route | Page |
| --- | --- |
| `/login` | Google sign-in and understandable OAuth failure messages |
| `/employee`, `/employee/history`, `/employee/profile` | Employee summary, filterable history with per-row details, and profile |
| `/admin`, `/admin/employees`, `/admin/employees/:employeeId` | Admin landing page, searched and filtered directory, selected employee profile and salary history |
| `/access-denied`, unmatched routes | Access denied and page not found |

Keep dashboard and slip controls anchored to an explicit year and month. History can show all dates or a whole year, and selecting a month also selects a year. Reset returns all history in newest-first order. Handle `401` by clearing the UI auth state and returning to login, and handle ordinary request errors in the current view. A download uses the response filename and handles error JSON even when Axios requests a binary response.

## 8. Proposed REST contract

| Method and endpoint | Role | Purpose and parameters |
| --- | --- | --- |
| `GET /api/auth/me` | USER or ADMIN | Return signed-in role, display name, employee ID and CSRF token details for logout |
| `POST /api/auth/logout` | USER or ADMIN | Invalidate session, with a CSRF token. Returns 204. |
| `GET /api/employee/profile` | USER | Return own ID, name, department, title and email |
| `GET /api/employee/salary/summary` | USER | Return own selected month count and total, selected year total, and latest payment. Requires `year` and `month`. |
| `GET /api/employee/salary/history` | USER | Own payment list. Optional `year`, `month` with year, and `sort=asc\|desc`. |
| `GET /api/employee/salary/slip` | USER | Own monthly PDF. Requires `year` and `month`. |
| `GET /api/admin/departments` | ADMIN | Department ID and name options for the directory filter |
| `GET /api/admin/employees` | ADMIN | Employee directory. Optional `q` for name, ID or email and `departmentId`. |
| `GET /api/admin/employees/{employeeId}` | ADMIN | Selected employee profile |
| `GET /api/admin/employees/{employeeId}/salary/history` | ADMIN | Selected employee history with the same parameters as employee history |
| `GET /api/admin/employees/{employeeId}/salary/slip` | ADMIN | Selected employee monthly PDF. Requires `year` and `month`. |

Google login starts at `GET /oauth2/authorization/google`. The Spring Security callback completes login and redirects to the appropriate dashboard. The employee API has no target ID. Individual payment details can be rendered from the fields already returned in each history row.

Example history body for November 2026: `[{"id":42,"paymentDate":"2026-11-30","amount":"48000.00","description":"November disbursement"}]`. History returns `200 []` for a valid selection with no rows. Slips return `application/pdf` and `Content-Disposition: attachment; filename="Salary_Slip_EMP001_2026_11.pdf"`. History sorts by payment date and then ID, descending by default.

Use `400` for invalid parameters, including malformed IDs, missing required periods or month outside 1–12. Use `401` for a missing or expired session, `403` for insufficient authorization or invalid CSRF on protected requests, and `404` for a valid but missing employee or a month without a slip. Unexpected database and PDF failures return a safe `500`. The common error fields are `timestamp`, `status`, `error`, `message`, and `path`.

## 9. Proposed repository structure

```text
ESD-Project/
├── backend/                         Spring Boot, Maven Wrapper, Java tests
├── frontend/                        React, Vite, npm lockfile, UI tests
├── database/
│   ├── create_academic_erp.sql
│   ├── alter_academic_erp.sql
│   └── insert_academic_erp.sql
├── docs/
│   ├── requirements.md
│   ├── architecture.md
│   ├── api-documentation.md
│   ├── database-design/             UML source, editable design, single PDF
│   ├── testing.md
│   ├── viva-guide.md
│   └── demo-guide.md
├── AGENTS.md
├── PROGRESS.md
├── README.md
├── .env.example
├── .gitignore
└── supplied reference files at their existing paths
```

## 10. Development phases

| Phase | Objective and main files | Verification |
| --- | --- | --- |
| 1. Analyze | Read the four references and record the assignment, environment and gaps in `docs/requirements.md` | Cross-check allocation against catalog, rubric and UML |
| 2. Design | Review the database, RBAC, UI and API decisions in this proposal. After approval, detail contracts in `docs/architecture.md` and `docs/api-documentation.md`. | Check every requirement against the proposed contract and project scope |
| 3. Initialize | Create Maven Wrapper, backend configuration, entities and SQL scripts | Run all scripts on a clean MySQL schema and boot with schema validation |
| 4. Salary reads | Add repositories, services, DTOs and calculation logic | Test exact totals, multiple payments, filtering and empty history |
| 5. Google login and RBAC | Add Spring Security configuration, principal, role restrictions and session endpoints | Exercise callback identity checks, role and ownership boundaries, session and CSRF behavior |
| 6. Slip generation | Add PDF service and download handlers | Open generated A4 output and verify totals, pagination, error paths and authorization |
| 7. React UI | Build routes, dashboards, directory, history and downloads | Run UI tests and build Vite assets |
| 8. Integration | Connect browser routing and proxy, session, MySQL and app configuration | Check end-to-end use with synthetic records and real Google accounts |
| 9. Exceptions and regression | Complete automated suites and `docs/testing.md` | Run Maven and npm suites and reproduce representative error responses |
| 10. Database submission | Assemble editable UML, design text and single PDF under `docs/database-design/` | Inspect the exported PDF and reconcile every name against SQL and JPA |
| 11. Setup and viva guides | Complete README, API docs, viva and demo guides | Rehearse normal, exception, and feature-change walkthroughs |
| 12. Audit | Record final evidence and open issues in `PROGRESS.md` | Rerun clean builds and check the acceptance criteria and synthetic fixtures |

For each phase, record changed files, architectural decisions, commands run, observed outcomes and remaining gaps in `PROGRESS.md`.

## 11. Testing strategy

| Layer | Planned evidence |
| --- | --- |
| JUnit 5 and Mockito | Exact decimal totals, latest record including date ties, empty monthly and annual calculations, multi-payment months, date boundaries, invalid periods, missing employees and no-monthly-slip handling |
| Spring MVC and Security tests | JSON and PDF contracts, session expiry, verified and rejected identity handling, USER denied on every admin salary route, attempted target-ID override, ADMIN read access, CSRF-protected logout and safe error bodies |
| MySQL integration | Apply scripts to an isolated test schema. Exercise actual repository filters and ordering, constraints, case handling for email, and Hibernate validation. Use native MySQL on Linux to keep the required environment small. |
| PDF validation | Parse a generated PDF and verify content and total against fixtures. Inspect A4 readability and multi-page output with long descriptions and a larger month. |
| Frontend, Vitest and React Testing Library | Render fixture history, change and reset filters, handle loading, empty and error states, enforce route UX, handle `401` and test successful and failed downloads |
| Manual browser demo | Use separate configured Google accounts and verify actual callback, dashboards, downloads and logout. Exercise rejected account, forbidden access, invalid inputs and missing data against a running app. |

Automated identity fixtures will test application behavior. Genuine Google sign-in requires the user's configured client and two Google accounts and will have a separate observed result.

## 12. Requirement-to-deliverable traceability

| Source | Requirement | Planned deliverable and verification |
| --- | --- | --- |
| Use case 4.3 and rubric 1(a) | Login, salary display, history, monthly slip | Employee dashboard, history and download. Verify authenticated use and compare PDF contents and totals against seeded MySQL data. |
| Rubric 1(b) | Backend design covered in class | Spring layers and architecture notes. Walk one history request from controller to SQL and confirm any additional classroom conventions. |
| Rubric 1(c–d), 3(c) | Google OAuth and separate Admin/Normal User accounts | Spring Security and login UI. Demonstrate both real accounts, role navigation and server authorization. |
| Rubric 1(e–f), 3(b) | Normal and exception behavior, proper validation | API error contract and automated suites. Demonstrate `400`, `401`, `403`, and `404` with representative scenarios. |
| Rubric 2(a) | Relevant conceptual design | Editable PlantUML or Mermaid source and conceptual section in the design PDF. Compare to the supplied UML. |
| Rubric 2(b) | Logical object–relational design | Table/column and JPA mapping in the same PDF. Compare mapped columns and relationships with schema validation enabled. |
| Rubric 2(c) | Implementation design and SQL scripts | Implementation section in the same PDF and three named SQL scripts. Execute in order on a clean MySQL schema. |
| Rubric 3(a) | Normal demo | Demo guide with employee sign-in, history, month selection, slip and logout. Rehearse against seeded MySQL. |
| Rubric 3(d) | Explain changes across layers | Viva guide with code references and modification walkthroughs. Trace an added filter and a changed salary calculation through affected code and tests. |
| Project brief | Employee isolation, read-only admin, search, filters, multiple monthly payments | Scoped APIs, design documents and regression tests. Show a USER cannot change the salary target and totals include each matching row. |
| Project brief | Reproducible setup, accessible UI, error recovery and safe configuration | README, env example, setup guides, automated build commands, and browser checks. |

Rubric numbering follows the official deliverables sheet. [Course deliverables, p. 1](../CSE513B_ESD_Project_Deliverables.pdf)

## 13. Linux development environment

| Tool | Inspected state and project need |
| --- | --- |
| Linux, CPU and memory | Ubuntu 26.04.1 LTS x86_64, Intel Core i5-8265U, 7.6 GiB usable RAM |
| Java | Default `java` and `javac` are OpenJDK 17. No JDK 21 was found in the system JVM directory or installed according to APT. Install JDK 21 and point `JAVA_HOME` at it. |
| Maven | System Maven 3.9.12 is available. The project will ship its own Maven Wrapper, which will need access to Maven dependencies on first use. |
| Node.js and npm | Neither is on PATH. Local APT metadata offers Node.js 22.22.1, which meets Vite's 22.12+ requirement. Use Node.js 22 LTS and npm. [Vite requirements](https://vite.dev/guide/) · [Node.js release lines](https://nodejs.org/en/about/previous-releases) |
| MySQL | MySQL 8.4.13 server and client are installed. No local Unix socket connection was available. The sandbox blocked service status and TCP socket probes, so the service state and database connectivity remain unverified. |
| Git and browser | Git, curl and Firefox are available. Firefox can exercise the browser and OAuth flows. |
| Document tooling | Poppler, Graphviz and LibreOffice are available. Choose and verify a repeatable UML render and PDF export during the design deliverable phase. |
| OAuth and networking | Google Cloud OAuth web-client credentials, two distinct test accounts, and network access to obtain dependencies and reach Google's OAuth service are required for full verification. |

Commands for the post-approval Ubuntu setup, using packages available in the inspected APT metadata:

```bash
sudo apt update
sudo apt install openjdk-21-jdk nodejs npm
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
java -version
javac -version
node --version
npm --version
sudo systemctl enable --now mysql
mysqladmin ping
```

Package installation, provisioning MySQL and retrieving dependencies are pending. The future README will describe schema setup, two-account provisioning, wrapper builds and npm commands with the actual project files.

## 14. Approved design choices

1. **Salary meaning and periods.** Use calendar periods based on `payment_date` and INR. Slips itemize actual disbursements.
2. **Administrator scope and identity.** Require a verified Google email that matches a registered employee. Use two distinct demo accounts and a backend-configured admin allowlist. ADMIN can read employee histories and slips. Keep the original three-table model. Stable demo addresses are assumed.
3. **Physical schema.** Use string employee IDs such as `EMP001` and positive two-decimal disbursements. Allow multiple payments per month. Use synthetic demonstration data.
4. **History and slip behavior.** Require a year with a month filter. An unmatched history filter returns an empty list. A month with no slip returns HTTP `404`.
5. **Classroom conventions.** Additional instructor-specific backend and SQL conventions remain open if they apply.
