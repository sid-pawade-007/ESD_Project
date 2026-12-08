# Viva preparation · Employee View Salary History

**MT2026097 · Academic ERP · Use case 4.3**

Start with one example. November 2026 has two disbursements for the seeded USER, ₹50,000.00 and ₹1,250.75. Follow the employee ID from the Google login session to the SQL query and then to the screen or slip. Practise the normal and exception flows in the [demo guide](demo-guide.md). Use the [source walkthrough](codebase-guide.md) for file locations and the [architecture diagrams](architecture.md) to explain communication between layers.

## Backend and HTTP

1. **What does Java do in the project?** Java implements the backend classes, including the controllers, security rules and salary calculations. `pom.xml` selects Java 21.
2. **What does Spring Boot do?** It starts the application and configures common infrastructure using the dependencies and settings. `SalaryHistoryApplication.main` launches it through `SpringApplication.run`.
3. **What is inversion of control?** Spring manages application objects called beans and connects them when the application starts. For example, Spring creates the controller and the service it needs.
4. **What is dependency injection?** Dependencies are passed into an object. The constructor of `EmployeeController` receives a `SalaryReadService`, so the controller uses the service instance Spring supplies.
5. **What does a controller do?** It defines an HTTP route, reads the request and calls the business logic. `EmployeeController.history` gets the signed-in employee ID and passes it with the selected filters.
6. **What does a service do?** It applies application rules. `SalaryReadService.getHistory` checks that an employee exists, validates the period and chooses the query. `SalarySlipService.generate` assembles a printable statement.
7. **What does a repository do?** It provides methods for accessing database data. `SalaryDisbursementRepository` has methods for employee history, summary and latest payment.
8. **What is a REST API in this app?** It is an HTTP interface the frontend uses to fetch resources. `GET /api/employee/profile` returns the signed-in employee's profile in JSON.
9. **Why is history a GET request and logout a POST?** History reads records. Logout changes the session, uses a POST and requires a CSRF token. A successful logout returns `204` with an empty response body.
10. **Why have entities and DTOs?** An entity models data for JPA, such as `SalaryDisbursement`. A DTO describes what crosses the API, such as `SalaryPayment` with an ID, payment date, amount and description.
11. **Where is the mapping code?** `SalaryReadService.toPayment` builds payment DTOs and `getProfile` builds a profile DTO. `EmployeeRepository.searchDirectory` builds a projection in JPQL. There is no separate mapper framework.
12. **What is the difference between Spring Data JPA and Hibernate?** Spring Data JPA implements repository interfaces. JPA defines the persistence API and annotations, and Hibernate implements JPA and issues the SQL.
13. **What does a derived query mean?** Spring Data derives a query from a method name. `findByEmployeeIdAndPaymentDateBetween` follows the employee association's ID and restricts the payment date.
14. **What does the global exception handler do?** `ApiExceptionHandler` catches MVC errors and converts them to `ApiError` with a status and a safe message. The security filter chain handles its own access errors before MVC runs.
15. **How are request parameters validated?** Spring binds typed inputs. `HistoryQuery` uses `@Pattern` for sort, and `AdminController` specifies an ID pattern and positive department ID. `SalaryPeriod` checks year 1000–9999, month 1–12 and the year-with-month rule.
16. **What are Maven and the Maven Wrapper?** Maven resolves dependencies, compiles Java, runs tests and packages the JAR. `backend/mvnw` uses the project-pinned Maven version. Run `./mvnw clean verify` from `backend/`.
17. **What is embedded Tomcat?** It is the HTTP server started by Spring Boot inside the backend process. It listens on port 8080 by default and manages the servlet session.
18. **Why is HikariCP used?** HikariCP is the JDBC connection pool configured by Spring Boot. It reuses connections between queries, including the connections serving profiles, totals and slips.

## Database and ORM

19. **Which tables are used?** `Departments` holds department metadata, `Employees` holds identity and profile information, and `Employee_Salary` records each individual payment.
20. **What is a primary key?** It uniquely identifies a row. `employee_id` is the employee key, `department_id` is the department key, and `id` identifies a salary payment.
21. **What is a foreign key?** It requires a matching row in another table. `Employees.department` points to `Departments.department_id`. `Employee_Salary.employee_id` points to `Employees.employee_id`.
22. **What are the relationship cardinalities?** Each employee has one department and each disbursement has one employee. A department can have many employees or none, and an employee can have many payments or none.
23. **Why is employee email unique?** The backend must map a Google email to one employee. `uq_employees_email` enforces uniqueness and the column uses a case-insensitive, accent-sensitive collation.
24. **What does the amount check do?** `chk_salary_amount_positive` enforces `amount > 0` in MySQL. This rule applies when a privileged operator loads or changes payment data.
25. **How is the schema normalized?** Department facts are stored in Departments, employee facts in Employees, and payment facts in Employee_Salary. Foreign keys link them. Monthly and annual totals are derived, so they cannot go out of sync with a stored total column.
26. **Where is a join used?** `EmployeeRepository.searchDirectory` joins `employee.department` and selects its name and ID with the employee profile. MySQL can return the needed information together.
27. **Why is there a composite salary index?** `idx_salary_employee_date_id` starts with employee ID, then payment date and payment ID. The order matches the employee filter and supports date-range reads and stable sorting.
28. **What do `@Entity`, `@Table` and `@Column` do?** They tell JPA which classes, tables and columns to map. For example, `SalaryDisbursement.amount` maps to the `amount` column with precision 12 and scale 2.
29. **What do `@Id` and `@GeneratedValue` do?** `@Id` identifies the entity key. `GenerationType.IDENTITY` uses database-generated keys for `Department` and `SalaryDisbursement`. `Employee` has an assigned string ID.
30. **What do `@ManyToOne` and `@JoinColumn` do?** They map the relationship and its FK column. In `SalaryDisbursement`, many payment rows can refer to one employee, with `employee_id` on the payment table.
31. **Why use lazy associations?** The owning relationship can be fetched when needed. `EmployeeRepository.findById` requests the department explicitly using `@EntityGraph` because the profile needs it. There are no parent-side `@OneToMany` collections in this project.
32. **Why use `BigDecimal` and `DECIMAL(12,2)`?** Both represent decimal money exactly. The database can sum amounts such as 50000.00 and 1250.75 without binary floating-point rounding.
33. **Why use `LocalDate` with SQL `DATE`?** A disbursement is recorded on a calendar day. `LocalDate` preserves that day for filtering without requiring a clock time or time zone.
34. **What is schema validation?** `ddl-auto: validate` checks that the existing MySQL schema matches the Hibernate entity mapping at startup. The schema verifier checks named keys, constraints and indexes separately.
35. **What is the script order and why?** `create_academic_erp.sql` makes the tables and primary keys. `alter_academic_erp.sql` adds constraints and indexes. `insert_academic_erp.sql` loads departments before employees and employees before their salary rows.
36. **Why is the database account read-only?** Runtime features only retrieve data. `academic_erp_app@127.0.0.1` has table-level SELECT grants on the three tables. Provisioning and authorized data setup use a separate local administrator connection.

## Authentication, authorization and sessions

37. **How are authentication and authorization different?** Authentication establishes who signed in. Authorization decides which operations that person can perform. Google sign-in and employee lookup establish identity. Spring Security checks access to each API.
38. **How do OAuth 2.0 and OpenID Connect fit here?** OAuth 2.0 supplies the authorization-code flow. OpenID Connect adds identity information in an ID token. Spring validates the token before `GoogleOidcUserService` uses its email claims.
39. **What happens in the authorization-code flow?** Spring redirects the browser to Google. Google returns a short-lived code through the callback. Spring exchanges that code on the server and validates the ID token, then resolves the employee.
40. **What do state, nonce and PKCE protect?** State ties the callback to the initiated request. The nonce ties the ID token to the login attempt. PKCE ties the code exchange to the server-generated verifier. Spring handles these details in the OAuth flow configured by `SecurityConfig.configureGoogle`.
41. **What are the client ID and client secret?** They identify the web app and authenticate its server during the Google token exchange. The project reads them as `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in the backend.
42. **What is a redirect URI?** It is the exact browser URL Google returns to. The React demo uses `http://localhost:5173/login/oauth2/code/google`, which Vite forwards to Spring. The Google Console and `ERP_GOOGLE_REDIRECT_URI` must agree.
43. **What happens after Google verifies the email?** `resolveIdentity` checks that the email is verified and comes from an accepted Gmail or Workspace identity, normalizes it and calls `EmployeeRepository.findByEmailIgnoreCase`. Successful Google sign-in alone cannot create an ERP session if no employee matches.
44. **What can ADMIN and USER do?** USER can read their own profile, totals, history and slips. ADMIN can read the directory and selected employees' profiles, histories and slips. The route rules give each role its own endpoints.
45. **How does the administrator allowlist work?** `ERP_ADMIN_EMAILS` supplies normalized emails to the backend. After finding an employee match, `resolveIdentity` assigns ADMIN if the matching email is on the list. Otherwise it assigns USER.
46. **Why is there no authentication or role table?** Google handles external identity. The existing unique employee email ties it to the employee record. The backend configuration supplies the ADMIN list and Spring maintains the session.
47. **What is an HTTP session?** It is server-side state associated with later requests from the same browser. The ERP principal contains the employee ID and role. The browser sends `JSESSIONID` to identify the session.
48. **What do the cookie flags mean?** HttpOnly keeps JavaScript from reading the session cookie. SameSite=Lax limits cross-site sending while supporting the OAuth navigation. Secure requires a secure transport. The README configures the flag for local HTTP and keeps it true for HTTPS.
49. **What happens on sign-in and timeout?** Spring changes the session ID on login. The server expires idle sessions after 30 minutes. A protected API then returns `401`, and the React app asks the user to sign in.
50. **What is CSRF?** A different site can try to trigger an action using the browser's existing session cookie. Spring protects logout by requiring the CSRF header supplied by `GET /api/auth/me`.
51. **What is CORS?** It controls browser access across origins. Spring's configuration grants no cross-origin access for this localhost setup. Vite lets the browser use same-origin routes for the frontend and the API.
52. **How does the backend prevent IDOR?** USER routes take the employee ID from `ErpPrincipal`. A frontend-supplied employee ID does not select another user's records. ADMIN target paths are protected by a server-side role gate.
53. **What is the principle of least privilege here?** Give each actor only the access they need. USER reads their own records, ADMIN gets authorized cross-employee reads, and both roles use a MySQL account limited to SELECT.
54. **What do `401` and `403` mean in this project?** `401` means a protected request has no valid session. `403` means a signed-in request lacks the required role or fails a CSRF check.

## Frontend and tooling

55. **What is a React component?** It is a function that renders part of the interface. `EmployeeDashboard` renders the overview and composes cards, controls and recent history.
56. **What is JSX?** It describes UI structure inside JavaScript. For example, `<SalarySlipControl ... />` creates the shared PDF control with the parent page's loader and availability data.
57. **What are props and state?** Props are inputs from a parent component. State records changing values such as a selected month. Changing `selection` in `EmployeeDashboard` triggers a render and a new summary request.
58. **What hooks are used and why?** `useState` tracks selections and request outcomes. `useEffect` triggers loading and aborts old requests inside `useResource`. `useMemo` lets the dashboard reuse its derived default period until history changes.
59. **How does routing work?** `main.jsx` mounts a `BrowserRouter`. `App.jsx` maps paths such as `/employee/history` and `/admin/employees/:employeeId` to their React components.
60. **Does a React protected route secure the data?** `RoleRoute` selects UI navigation and access-denied views. Spring Security independently checks the actual REST request and decides whether to return any records.
61. **How does React make a request?** Functions in `api.js` call Axios with relative URLs and period parameters. `useResource` gives a page data or an error after the promise settles.
62. **What is Vite and why use its proxy?** Vite serves the UI during development and builds the production bundle. The proxy forwards API and OAuth paths from port 5173 to Spring Boot while keeping one browser origin.
63. **Where is authentication state loaded?** `loadSession` in `App.jsx` calls `GET /api/auth/me` and treats its `401` as a signed-out session. An Axios interceptor signals expiry when another protected API returns `401`.
64. **How does a page show loading, empty and error states?** `useResource` tracks loading and failure, and `Status` shows feedback or a retry. `SalaryTable` handles an empty payment list, which is a valid API result.
65. **How does the browser download a slip?** `api.js` requests a Blob, checks `application/pdf`, chooses the attachment filename and clicks a temporary download link. It revokes the object URL afterward.

## Salary business rules

66. **How is the monthly amount calculated?** `SalaryReadService.getSummary` passes the month's first and last dates to `summarize`, which counts and sums payments belonging to the employee in that range.
67. **How is the annual amount calculated?** `getSummary` also creates a year-only `SalaryPeriod`. The same query sums all payments from January 1 through December 31 of that year.
68. **What amounts should the November fixture show?** EMP001's November 2026 sum is ₹51,250.75 from two rows. The seeded 2026 total is ₹1,49,750.75 from January, October and both November payments.
69. **How is salary history filtered and ordered?** The backend scopes by employee and optionally by date. It orders on `paymentDate` and then `id`. The React filter sends a year with a month and passes the chosen sort order.
70. **Why can an employee have two payments on the same date?** Each payment has its own primary key. The salary index on employee, date and ID supports reads without a uniqueness constraint on employee and date.
71. **What determines the default month and the year dropdown?** `latestPeriod` uses the latest payment date and `paymentYears` extracts the distinct available years. The current calendar period is a fallback when history is absent.
72. **How is a PDF generated?** `SalarySlipService.generate` reads the monthly history in ascending order and the employee profile, sums the amounts using `BigDecimal`, and draws an A4 document with PDFBox. The controller returns those bytes as an attachment.
73. **What happens when a month has no payments?** A valid history filter returns `200 []` and the monthly total is zero. The UI disables a download when it knows there are no payments. A direct slip request returns `404`.
74. **How would you show that this works?** Use the authenticated November demonstration and compare the two payment rows, the overview total and the PDF total. Use the HTTP checks for missing sessions, wrong roles and invalid values. The [verification record](../PROGRESS.md) separates real Google sign-in from isolated tests.
