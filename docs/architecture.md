# Architecture · Academic ERP salary history

**MT2026097 · Use case 4.3**

The browser handles navigation and presentation. Spring Boot owns identity, access checks and business rules. MySQL stores the registered employees and actual payment records. The application account reads the three tables with table-level `SELECT` grants. [Database design](database-design/README.md)

## Browser, Vite, Spring Boot and MySQL

```mermaid
flowchart LR
    B["Browser · React and Axios"]
    V["Vite · localhost:5173"]
    S["Spring Boot · 127.0.0.1:8080"]
    M["MySQL · 127.0.0.1:3306"]
    G["Google · OAuth 2.0 and OpenID Connect"]
    B <-->|"Pages, same-origin API, session cookie"| V
    V <-->|"Proxy /api, /oauth2 and /login/oauth2"| S
    S <-->|"HikariCP and JDBC · SELECT"| M
    B <-->|"Google account prompt and callback redirect"| G
    S <-->|"Server-side code exchange and ID token"| G
```

Vite serves the React application and proxies API and OAuth routes to Spring. The browser therefore uses `localhost:5173` for the login page, callback and Ajax requests. In [vite.config.js](../frontend/vite.config.js), both development and preview use the proxy, preserve the request host with `changeOrigin: false` and fail if port 5173 is taken. The target uses `ERP_PORT` from Vite's shell and defaults to 8080. The backend binds to 127.0.0.1 by default.

Spring Security's CORS configuration gives arbitrary foreign origins no permission to read the APIs. Vite makes the normal browser requests same-origin, while [api.js](../frontend/src/api.js) configures Axios with `withCredentials: true`. Cookies identify browser sessions. JavaScript sends the CSRF header on logout. The [setup guide](../README.md#start-the-local-application) has the two launch commands.

## Spring Boot request layers and error handling

```mermaid
flowchart TD
    A["Tomcat receives request"] --> B["Spring Security filter chain"]
    B -->|"Session missing or access denied"| F["SecurityConfig writes 401 or 403"]
    B -->|"Authorized"| C["Spring MVC controller validates input"]
    C --> D["Service applies project rules"]
    D --> E["Repository queries through JPA and Hibernate"]
    E --> M["MySQL connection from HikariCP"]
    C -->|"Binding or validation error"| X["ApiExceptionHandler"]
    D -->|"Invalid period, missing record or unexpected failure"| X
    X --> J["ApiError JSON · 400, 404 or generic 500"]
    D --> R["Response DTOs or PDF bytes"]
    R --> H["Controller sends JSON or PDF attachment"]
```

The MVC controllers bind requests and pass validated inputs and identities to the services. Repositories implement the queries, and Spring Data JPA creates the repository implementations at startup. Services build response DTOs from entity data. `SalarySlipService` returns bytes that the slip controller sends as a PDF attachment.

[ApiExceptionHandler.java](../backend/src/main/java/in/academic/erp/salary/exception/ApiExceptionHandler.java) handles MVC failures. It maps invalid periods and request binding errors to `400`, unknown employees and missing slips to `404`, and unexpected failures to a generic `500` message. Security decisions happen before the controller. [SecurityConfig.java](../backend/src/main/java/in/academic/erp/salary/security/SecurityConfig.java) writes its own `ApiError` responses for rejected API requests. OAuth failures follow a separate redirect to `/login?error`. A valid empty search or history returns `200` with `[]`.

## Google authorization-code sign-in and sessions

```mermaid
sequenceDiagram
    participant B as Browser
    participant V as Vite
    participant S as Spring Security
    participant G as Google
    participant M as MySQL
    B->>V: GET /oauth2/authorization/google
    V->>S: Forward initiation
    S-->>B: Redirect to Google with state, nonce and PKCE challenge
    B->>G: User chooses a Google account
    G-->>B: Redirect to registered callback with code and state
    B->>V: GET /login/oauth2/code/google
    V->>S: Forward code, state and session cookie
    S->>G: Exchange code using server credentials and PKCE verifier
    G-->>S: Token response with OpenID Connect ID token
    S->>M: Look up verified email in Employees
    alt Registered employee with acceptable Google identity
        S-->>B: Rotate session ID and redirect to /employee or /admin
        B->>V: GET /api/auth/me with session cookie
        V->>S: Forward session check
        S-->>B: Employee ID, display name, role and CSRF header details
    else Sign-in fails
        S-->>B: Redirect to /login?error
    end
```

Spring handles the authorization exchange and validates the ID token. `GoogleOidcUserService.resolveIdentity` then checks `email_verified`, accepts Gmail or a Google Workspace identity with a hosted domain claim, normalizes the email and queries `EmployeeRepository.findByEmailIgnoreCase`. It assigns ADMIN only after the employee matches and their email appears in `ERP_ADMIN_EMAILS`. The backend stores an `ErpPrincipal` in the authenticated session and rotates the ID on sign-in to prevent session fixation.

[application.yml](../backend/src/main/resources/application.yml) sets cookie-only tracking, HttpOnly, SameSite=Lax, a Secure flag controlled by `ERP_SESSION_COOKIE_SECURE`, and a 30-minute inactivity timeout. The browser uses the opaque `JSESSIONID` value and the backend holds the authentication state. A local HTTP demo sets the Secure flag to false. Google credentials stay in the backend environment.

For sign-out, `AuthController.currentSession` returns the CSRF header name and token. The React **Sign out** action calls `api.logout` with that header on `POST /api/auth/logout`. Spring checks the token and invalidates the session on success, deletes the cookie and returns `204`. A later protected request without a valid session returns `401`. The Axios interceptor in `onUnauthorized` signals `App` to show sign-in when a protected request gets `401`.

## Role checks and employee ownership

```mermaid
flowchart TD
    R["Protected GET request"] --> S{"Valid ERP session?"}
    S -->|"No"| N["401 · Sign in"]
    S -->|"Yes"| P{"Route matches the assigned role?"}
    P -->|"No"| F["403 · Access denied"]
    P -->|"USER on /api/employee/**"| U["Controller takes employee ID from ErpPrincipal"]
    P -->|"ADMIN on /api/admin/**"| A["Directory read, or validated path ID for target read"]
    U --> Q["Service reads only the resolved employee"]
    A -->|"Target read"| Q
    A -->|"Directory read"| D["Service returns matching employees or department options"]
```

`SecurityConfig.securityFilterChain` restricts the employee and admin route families independently. A USER request carries no employee selector in the endpoint contract. `EmployeeController` and `SalarySlipController.employeeSlip` use the session principal's ID. ADMIN controllers accept a target only after the backend role check. React's `RoleRoute` keeps the navigation consistent with the assigned role.

## Salary history and monthly slip

```mermaid
sequenceDiagram
    participant U as SalaryHistorySection
    participant C as Authorized controller
    participant S as SalaryReadService
    participant R as SalaryDisbursementRepository
    U->>C: GET history with optional year, month and sort
    C->>S: getHistory with resolved employee ID
    S->>S: SalaryPeriod checks bounds and resolves dates
    S->>R: Query employee rows, with date range if supplied
    R-->>S: Payment date and ID order
    S-->>U: SalaryPayment DTOs through Axios and Vite
    U->>U: Render rows, count and exact INR total
```

The employee and admin screens reuse `SalaryHistorySection`. The backend orders by date then ID. The UI adds whole paise using `BigInt` for the displayed total. The dashboard's monthly and annual totals use a separate summary endpoint. `SalaryReadService.getSummary` runs the exact database aggregate once for the selected month and once for the selected calendar year, and looks up the latest payment separately.

```mermaid
flowchart LR
    A["Download PDF · authorized GET with year and month"]
    B["SalarySlipController resolves owner or admin target"]
    C["SalarySlipService.generate reads ordered monthly payments"]
    D{"Any payments?"}
    E["404 JSON · missing slip"]
    F["Load employee profile, sum BigDecimal and render A4 with PDFBox"]
    G["PDF attachment · browser downloads Blob"]
    A --> B --> C --> D
    D -->|"No"| E
    D -->|"Yes"| F --> G
```

The slip service gets the same employee-scoped history in ascending order, loads the profile and renders an item per disbursement. It formats dates and Indian-grouped amounts and uses bundled Noto fonts. `SalarySlipControl` disables downloads for a month known to have no payments. The server independently returns `404` for a direct request to an unavailable slip.

## Database relationships

```mermaid
erDiagram
    Departments ||--o{ Employees : contains
    Employees ||--o{ Employee_Salary : receives
    Departments {
        int department_id PK
        varchar name
        int capacity
    }
    Employees {
        varchar employee_id PK
        varchar email UK
        int department FK
    }
    Employee_Salary {
        bigint id PK
        varchar employee_id FK
        date payment_date
        decimal amount
    }
```

Every employee belongs to one department. Every salary row belongs to one employee. A department can have zero employees and an employee can have zero or several disbursements. The diagram highlights join keys and salary fields. The exact case-sensitive table names, remaining attributes and constraints appear in the [database design PDF](database-design/MT2026097_Database_Design.pdf). Both JPA associations are required, lazy `@ManyToOne` references on the child. The login flow reuses the employee email and holds the allowlist in the server environment, so identity and roles require no separate table.
