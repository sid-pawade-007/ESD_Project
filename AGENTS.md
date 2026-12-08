# ESD project instructions

## Scope and sources

- Student roll number MT2026097. Implement Human Resources use case 4.3, Employee View Salary History, with read-only ADMIN support for the RBAC demonstration.
- Use [the allocation](ESD_Project_UseCase_Allocation.pdf), [the use-case catalog](Academic%20ERP%20Project%20Usecases.pdf), [the course deliverables](CSE513B_ESD_Project_Deliverables.pdf), and [the Academic ERP UML](ESD_Project_UML.jpg) as the primary references. Preserve all four files.
- [The approved design](docs/requirements.md) records the verified requirements and implementation decisions. Work one requested phase at a time and report its verification before advancing.
- Keep the project within use case 4.3. Salary changes and disbursements, employee and department CRUD, faculty workflows, and other ERP modules are outside scope.

## Implementation conventions

- Use Java 21, Spring Boot, Maven Wrapper, Spring Data JPA, Spring Security, Google OAuth, Jakarta Bean Validation, and MySQL. Use React, JavaScript, Vite, React Router, Axios and CSS for the frontend.
- Use constructor injection and the controller → service → repository flow. Return DTOs, validate period parameters, and translate expected failures into safe HTTP responses. Employee routes derive identity from the principal and backend admin authorization controls employee-targeted reads.
- Keep the original table and column names. Use named SQL scripts in create, alter, insert order and Hibernate schema validation. Store positive two-decimal INR amounts and date-only disbursement dates. Use calendar periods based on `payment_date`. Require a year with a month filter, return an empty history list for no matches, and return HTTP 404 for a missing monthly slip.
- Verify the Google email against a registered employee before assigning access. Use two separate Google accounts and a backend admin allowlist. Permit read-only admin salary access. Keep credentials and allowlist values in backend environment configuration.
- Use synthetic employee and salary data. Keep credentials, dependencies and build output out of Git. Develop using local Git. Obtain explicit authorization before pushing to GitHub.
- Obtain user approval before system-wide installations, sudo, system configuration changes, or requiring credentials. Prefer project-local or temporary tooling for verification.
- Preserve the requested single database design PDF and editable sources, and document setup, API behavior, tests, the demo, viva questions and feature-change walkthroughs.

## Verification and progress

- Update [PROGRESS.md](PROGRESS.md) for each phase. Record the objective, changed files, important decisions, executed commands and results, and outstanding checks.
- Use automated unit, HTTP/security and frontend tests plus native MySQL verification. Track live Google login with the two configured accounts separately from automated auth fixtures.
