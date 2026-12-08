# Academic ERP · Employee View Salary History

**MT2026097 · Human Resources · Use case 4.3**

> Ask the employee to login and then display the salary, the history of salary disbursements, also allow them to download the salary slip of a particular month.

The React portal uses Spring Boot's Google sign-in and reads salary data from MySQL. The quoted problem statement is from the [official use-case catalog, §4.3](Academic%20ERP%20Project%20Usecases.pdf).

## Features and scope

- **USER** sees their own profile, monthly and annual disbursement totals, filterable history and monthly PDF slips. The overview starts at the latest paid month when history exists.
- **ADMIN** can search employees by name, ID or email, filter by department, and open employee profiles, salary histories and monthly slips.
- Spring Security verifies a Google identity, matches it to an employee, and assigns a server-side role. All runtime database access is read-only. Employee maintenance, payroll calculation and payment processing are separate ERP use cases.

**Stack** · Java 21, Spring Boot 4.0.10, Spring MVC, Spring Security OAuth2 Client, Spring Data JPA/Hibernate, MySQL 8.4 and PDFBox 3.0.8. The frontend uses React 19, React Router, Axios, Vite 8 and CSS. Tests use JUnit, MockMvc, H2, Vitest and Testing Library.

| Path | Contents |
| --- | --- |
| `backend/` | Maven Wrapper, Spring Boot source and Java tests. The main package is `in.academic.erp.salary`. |
| `frontend/` | React routes and components, Axios client, Vite proxy, npm lockfile and frontend tests. |
| `database/` | Original create, alter and insert SQL scripts. |
| `scripts/` | Linux MySQL provisioning and read-only inspection scripts. |
| `docs/` | Architecture, API reference, database design, code walkthrough, viva and demo guides. |

[Approved design](docs/requirements.md) · [REST API](docs/api-documentation.md) · [Database design PDF](docs/database-design/MT2026097_Database_Design.pdf) · [Current progress](PROGRESS.md)

## Local prerequisites

Inspect the current toolchain first.

```bash
java -version
javac -version
node --version
npm --version
mysql --version
mysqld --version
```

Use Bash on Linux, JDK 21, MySQL **Server** 8.4 and its client, Node.js **22.12 or newer**, npm, and a browser. Use a workstation with internet access for dependency downloads and Google sign-in. The Maven Wrapper uses Maven 3.9.12. A separate Maven install is optional. [Vite prerequisites](https://vite.dev/guide/) · [Apache Maven Wrapper](https://maven.apache.org/tools/wrapper/)

On Ubuntu, check package candidates. The following package names apply to Ubuntu installations whose repositories offer JDK 21, MySQL 8.4 and a compatible Node version. On an older release, obtain the required versions from a supported distribution before continuing. [Ubuntu MySQL setup](https://ubuntu.com/server/docs/how-to/databases/install-mysql/)

```bash
sudo apt update
apt-cache policy openjdk-21-jdk mysql-server nodejs npm
sudo apt install openjdk-21-jdk mysql-server nodejs npm
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
(cd backend && ./mvnw --version)
```

Run the project commands from the project root, the directory containing this README, `backend/` and `frontend/`. On the first setup of a fresh copy or ZIP extraction, install frontend dependencies from the included `frontend/package-lock.json`.

```bash
(cd frontend && npm ci)
```

## Provision a local MySQL schema

Provisioning is a one-time step for a fresh database. If `academic_erp` and the application account are already configured, skip provisioning and account mapping and use the [routine start commands](#start-the-local-application).

For the installed MySQL service, start it if inactive. If startup fails, inspect its status and recent logs from your host terminal.

```bash
systemctl is-active mysql
sudo systemctl start mysql
mysqladmin --protocol=SOCKET --socket=/run/mysqld/mysqld.sock ping
# If startup fails:
systemctl status mysql --no-pager
sudo journalctl -u mysql -n 50 --no-pager
```

Run the setup script from a local terminal as your normal user. It expects the local MySQL `root` account to accept the `sudo` Unix-socket login used by the Ubuntu setup. The script asks you to choose and confirm the application password through hidden prompts. For an existing application account, enter its current password.

```bash
bash scripts/provision-mysql.sh
```

The setup creates `academic_erp` as needed and runs `create_academic_erp.sql` → `alter_academic_erp.sql` → `insert_academic_erp.sql`. It gives `academic_erp_app@127.0.0.1` `SELECT` on each of `Departments`, `Employees`, and `Employee_Salary`. It compares the installed schema and the synthetic fixture with the project definitions, then verifies the grants, TCP login, and reads from all three tables. An interrupted run can be retried if the schema is empty or its structure matches the SQL and the fixture is either empty or complete. Partial table definitions, conflicting data, or other account grants require review before setup continues. The strict seed check is intended for the original fixture before you map live demo accounts. [Database implementation baseline](docs/database-design/README.md)

Setup uses the private `.env` for local settings and creates a mode-600 copy of `.env.example` if needed. The chosen database password stays in memory for the checks and backend process. Startup uses `jdbc:mysql://127.0.0.1:3306/academic_erp`, `academic_erp_app`, and Hibernate schema validation. Wait for `Initialized JPA EntityManagerFactory` and `Started SalaryHistoryApplication`. The backend runs in that terminal until you press Ctrl+C. The grant and TCP check results are saved to the ignored `scripts/mysql-provision.log`.

After registering demo emails, use the regular backend startup command below. To inspect the installation or validate just the schema with the demo data in place, use these read-only commands.

```bash
bash scripts/check-mysql.sh --verify-app-login
bash scripts/verify-mysql-schema.sh --schema-only
```

## Google OAuth for the local demo

### 1. Set up the consent screen

1. Sign in to Google Cloud Console and select your existing project. Open **Google Auth Platform**. If prompted, select **Get started**.
2. In **Branding**, set the app name to **Academic ERP** and choose a user support email. Fill in the developer contact email when prompted and save.
3. In **Audience**, choose **External** for a demo with Gmail accounts and keep the app in **Testing**. Select two distinct Gmail or managed Google Workspace accounts that you control. Add them as test users when your Google project requires it. Google's basic sign-in scopes can be exempt from the test-user restriction. Academic ERP still requires a matching employee. [Google OAuth audience settings](https://support.google.com/cloud/answer/15549945)
4. In **Data Access**, use the basic OpenID Connect scopes `openid` and `email`. The Spring app sends those scopes when it opens Google sign-in. [Google Auth Platform setup](https://support.google.com/cloud/answer/15544987) · [Google OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect)

### 2. Configure the web application client

In **Google Auth Platform → Clients**, open your existing **Web application** client. If you need a client, choose **Create client → Web application**. Add this exact entry under **Authorized redirect URIs** and save. [Google web server OAuth setup](https://developers.google.com/identity/protocols/oauth2/web-server)

```text
http://localhost:5173/login/oauth2/code/google
```

**Port 5173 is sufficient for the React portal.** The browser returns to Vite on 5173, which forwards the callback to Spring Boot on 8080. The app uses a server-side OAuth code flow, so leave **Authorized JavaScript origins** empty for this client. For a separate backend-only test, also register `http://localhost:8080/login/oauth2/code/google` and set `ERP_GOOGLE_REDIRECT_URI` to that URI for the backend-only run. Use one matching URI per run and open the browser on `localhost`. [Google redirect URI matching](https://developers.google.com/identity/openid-connect/openid-connect)

### 3. Map the demo accounts to the existing employees

For a newly provisioned demo, use the employee account for `EMP001` and the administrator account for `EMP002`. Spring matches the verified Google email against `Employees.email`. An employee whose email also appears in `ERP_ADMIN_EMAILS` receives `ADMIN`. The other registered employee receives `USER`. Retain your existing mappings when the accounts already work.

Open a local MySQL administrator session with interactive history disabled.

```bash
sudo env MYSQL_HISTFILE=/dev/null mysql --no-defaults --no-login-paths --protocol=SOCKET --user=root --database=academic_erp
```

In that local session, select the two rows and replace the placeholders with the exact addresses. Verify both addresses before committing. Use `ROLLBACK;` if the update or verification is incorrect.

```sql
START TRANSACTION;
SELECT employee_id, email FROM Employees WHERE employee_id IN ('EMP001', 'EMP002');
UPDATE Employees SET email = '<USER_GOOGLE_EMAIL>' WHERE employee_id = 'EMP001';
UPDATE Employees SET email = '<ADMIN_GOOGLE_EMAIL>' WHERE employee_id = 'EMP002';
SELECT employee_id, email FROM Employees WHERE employee_id IN ('EMP001', 'EMP002');
-- After verifying both rows, run COMMIT in your terminal.
```

This setup updates only the two demo email fields. Keep `EMP003` as the empty-history example and use the existing read-only application account for app traffic.

### 4. Set the private backend environment

Open the ignored root `.env` in a local editor and keep its file permissions at mode 600. Use the values from your web client and put only the administrator's registered email in the allowlist. The MySQL password can still be entered at the hidden startup prompt. Keep these values in your local environment.

```bash
if [[ ! -e .env ]]; then
  (umask 077; set -o noclobber; cat .env.example > .env)
fi
chmod 600 .env
```

```dotenv
GOOGLE_CLIENT_ID='<WEB_CLIENT_ID>'
GOOGLE_CLIENT_SECRET='<WEB_CLIENT_SECRET>'
ERP_ADMIN_EMAILS='<ADMIN_GOOGLE_EMAIL>'
ERP_GOOGLE_REDIRECT_URI='http://localhost:5173/login/oauth2/code/google'
ERP_SESSION_COOKIE_SECURE=false
```

| Variable | Use and default |
| --- | --- |
| `ERP_DB_URL` | Backend JDBC URL. Defaults to `jdbc:mysql://127.0.0.1:3306/academic_erp`. |
| `ERP_DB_USERNAME` | Defaults to the read-only `academic_erp_app` account. |
| `ERP_DB_PASSWORD` | Required for MySQL. Leave empty to enter it at the routine startup prompt. |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Web client ID and active secret, both required for Google sign-in. |
| `ERP_ADMIN_EMAILS` | Comma-separated backend allowlist. Empty by default. Include the registered ADMIN email. |
| `ERP_GOOGLE_REDIRECT_URI` | Use the exact browser callback on port 5173 for React. Spring defaults to port 8080 for a backend-only run. |
| `ERP_SESSION_COOKIE_SECURE` | Defaults to `true`. Set `false` for the HTTP localhost demo and use `true` with HTTPS. |
| `ERP_BIND_ADDRESS` | Backend listen address, default `127.0.0.1`. |
| `ERP_PORT` | Backend port, default `8080`. If changed, export the same value in the Vite shell. |

The backend shell sources `.env` as Bash assignments. Provide private values there only. The React client needs the public local URL and uses the Vite proxy.

## Build and test

From the repository root, verify the Java backend and the frontend against their pinned dependencies.

```bash
(cd backend && ./mvnw clean verify)
(cd frontend && npm run build && npm test)
```

The backend suite uses H2 and synthetic OIDC identities. The frontend suite uses Vitest, Testing Library and fixture responses on the Axios client. These tests can run with MySQL and Google sign-in offline once the dependencies are installed.

## Start the local application

Start the installed MySQL service if it is inactive, then start Spring Boot in the first terminal. The subshell loads your existing private `.env` and prompts for the database password when that value is empty.

Run both startup commands from the project root. Select your JDK 21 first. Set `JAVA_HOME` to that installation if your shell otherwise selects another JDK.

```bash
(
  systemctl is-active --quiet mysql || sudo systemctl start mysql || exit 1
  set -a
  source ./.env || exit 1
  set +a
  if [[ -z ${ERP_DB_PASSWORD:-} ]]; then
    IFS= read -rsp 'MySQL application password: ' ERP_DB_PASSWORD || exit 1
    printf '\n'
    export ERP_DB_PASSWORD
  fi
  cd backend
  exec ./mvnw spring-boot:run
)
```

Wait for `Started SalaryHistoryApplication`. In a second terminal, start the React frontend.

```bash
(cd frontend && npm run dev)
```

Open the portal from another terminal or enter the URL in your browser.

```bash
xdg-open http://localhost:5173
```

Vite proxies `/api`, `/oauth2`, and `/login/oauth2` to Spring Boot on port 8080. If `ERP_PORT` changes, export the same backend port in the Vite terminal. Stop the dev server before using `npm run preview`. Preview uses the same proxy and browser port.

## Stop and restart

Press Ctrl+C in the Vite terminal and in the Spring Boot terminal. MySQL may remain running for other applications. For a restart, repeat the two [routine start commands](#start-the-local-application). Signing out first is useful when rehearsing both accounts. Restarting the backend clears its in-memory sessions.

## Verify both Google accounts

Use the [5–10 minute demo](docs/demo-guide.md) to sign in and sign out with each account, compare the November payment totals and show expected failures. The [exception-flow checklist](docs/exception-flow-checklist.md) provides the HTTP details.

## Demonstrate and troubleshoot

- Trace a request with the [architecture diagrams](docs/architecture.md), [source walkthrough](docs/codebase-guide.md) and [REST API reference](docs/api-documentation.md).
- Prepare with the [viva questions](docs/viva-guide.md) and [feature-change walkthroughs](docs/feature-modification-guide.md).
- Use the [troubleshooting guide](docs/troubleshooting.md) for MySQL connectivity, password validation, OAuth callbacks, port conflicts, Java and empty slips.
- See the [final audit](docs/final-audit.md) for rubric coverage, fixes, test evidence and the submission file list.

## Academic submission

The course brief specifies the working software (40%), a single database design PDF (20%), and an individual demonstration and viva (40%). Use `MT2026097_ESD_Project.zip` for the software and submit [MT2026097_Database_Design.pdf](docs/database-design/MT2026097_Database_Design.pdf) separately for the database design. The ZIP also contains an identical copy for reference. Setup guides, tests, editable diagram and PDF sources, and course references support the deliverables. Use the [demo guide](docs/demo-guide.md) to rehearse the live portion. [Official deliverables](CSE513B_ESD_Project_Deliverables.pdf)

## Known limitations

- The project covers salary-history reads for an individual coursework demo. Totals reflect disbursements in the database. An unpaid month has no downloadable slip.
- Directory and history endpoints return lists without server-side pagination. Browser sessions are held in the running backend and expire after 30 minutes of inactivity.
- PDF characters outside the bundled Noto fonts display as `?`. The font set covers the included Latin, Devanagari, Bengali and Gujarati text.
- Live login with the two configured accounts was confirmed in Phase 8. The updated interface and PDF, live unregistered-account rejection and a full 30-minute browser timeout still have manual rechecks. [Verification record](PROGRESS.md)
