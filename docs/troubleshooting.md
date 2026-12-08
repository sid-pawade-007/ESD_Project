# Troubleshooting the local portal

Use the first failing layer as the starting point. MySQL listens on 3306, Spring locally on 8080, and the React app on 5173. Run the commands below on the project workstation. Restart only the affected application process after a configuration change.

## MySQL service, socket and account

### MySQL service is inactive or fails to start

```bash
systemctl is-active mysql
systemctl status mysql --no-pager
sudo journalctl -u mysql -n 50 --no-pager
sudo systemctl start mysql
```

Use the journal lines to find the startup error, then verify the service is active. An inactive service or refused TCP connection does not imply a missing database.

### MySQL error 2002

The MySQL client could not connect, often because the local Unix socket is absent or the service is stopped. Compare the local socket and TCP paths.

```bash
mysqladmin --protocol=SOCKET --socket=/run/mysqld/mysqld.sock ping
ss -ltn '( sport = :3306 )'
mysql --no-defaults --no-login-paths --protocol=TCP --host=127.0.0.1 --port=3306 \
  --user=academic_erp_app --password --ssl-mode=REQUIRED --database=academic_erp \
  --execute='SELECT CURRENT_USER(), DATABASE();'
```

The last command prompts locally for the app password. The application connects through TCP, even though the setup scripts use a Unix socket for admin operations. A responding MySQL server may still return an authentication error to a client with the wrong account.

If the TCP connection works but the setup or inspection scripts fail to authenticate `root`, check which local MySQL administrator login your server supports. These scripts expect the `sudo` Unix-socket login used in the documented Ubuntu setup. On a password-only installation, have its administrator use the [schema scripts and grant definitions](database-design/README.md) through the approved admin login.

### MySQL password validation error 1819

MySQL rejected a proposed password during account setup or password change. Review the active password policy through an authorized local administrator session.

```bash
sudo mysql --no-defaults --no-login-paths --protocol=SOCKET --user=root \
  --execute="SHOW VARIABLES LIKE 'validate_password.%';"
```

For a first-time setup, choose a compliant password at the hidden prompt and retry provisioning while the schema and original fixture still match. If the account already exists, use its configured password. Retain the server password policy. [MySQL password validation](https://dev.mysql.com/doc/refman/8.4/en/validate-password.html)

### Incorrect database credentials or Hibernate cannot initialize

Look at the earliest MySQL or JDBC message in the Spring log. `Access denied` generally means the username, host account or password was rejected. `Unknown database` indicates the JDBC target database is absent or misspelled. With an active connection, a Hibernate schema validation error points to a mismatch between a table or column and the mappings.

1. Use the interactive TCP command above. Expect `academic_erp_app@127.0.0.1` and `academic_erp`.
2. Check `ERP_DB_URL`, `ERP_DB_USERNAME` and the password in your local editor. The routine launch will prompt if `ERP_DB_PASSWORD` is empty. Use the app account for the backend.
3. If the account logs in but Spring reports a schema mismatch, use `bash scripts/verify-mysql-schema.sh --schema-only` for a read-only comparison. The command works with the configured demo emails. Use `bash scripts/check-mysql.sh --verify-app-login` to check provisioning status without changing any database records.

## Google sign-in

| Symptom | Diagnose and resolve |
| --- | --- |
| `redirect_uri_mismatch` | Compare the client's **Authorized redirect URIs** with `ERP_GOOGLE_REDIRECT_URI`. The React demo uses exactly `http://localhost:5173/login/oauth2/code/google`. The scheme, host, port, path and trailing slash matter. Open the portal on `localhost` and restart Spring after changing its environment. [Google redirect URI rules](https://developers.google.com/identity/protocols/oauth2/web-server) |
| A disabled or stale Google client secret | In **Google Auth Platform → Clients**, open the web client associated with `GOOGLE_CLIENT_ID` and verify it has an active secret. If replacing the secret, enter the active value into the private backend environment and restart Spring Boot before retesting. Google may accept the account prompt and reject the server's code exchange afterward. [Google client secret management](https://support.google.com/cloud/answer/15549257) |
| Google works but ERP shows a generic sign-in failure | Verify that you chose the intended Gmail or Workspace account and that its verified email matches the employee's registered email. Compare in a local administrator session. Apply the [mapping steps](../README.md#3-map-the-demo-accounts-to-the-existing-employees) only if an authorized mapping is missing. Check `ERP_ADMIN_EMAILS` separately if a registered user lands in the wrong role. |
| The Google sign-in button leads to HTTP `503` | Check that both `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` are present and nonempty in the backend process. `AuthController.googleUnavailable` responds when the application did not configure the OAuth filter. Restart Spring using the routine launch command. |

## Ports, environment and Java

### Backend port 8080 already in use

```bash
ss -ltnp '( sport = :8080 or sport = :5173 )'
```

Identify which process owns 8080. Stop an old Spring dev process from its terminal with Ctrl+C, then restart. If you deliberately use a different backend port, set `ERP_PORT` for both Spring Boot and Vite. Keep the browser-facing port at 5173 for the registered React callback.

### Vite port or proxy mismatch

Vite uses `strictPort: true` and stops instead of silently switching away from 5173. Stop an old Vite process if it already holds the port. If the UI loads but API calls show a proxy connection error, verify Spring is running and both terminals agree on `ERP_PORT`.

```bash
curl --silent --show-error --output /dev/null --write-out '%{http_code}\n' \
  'http://localhost:5173/api/auth/me'
```

With the services connected and no session, `401` confirms that the API path reached Spring. If deliberately changing the frontend port, adjust both Vite server settings, the browser URL and the exact OAuth callback registration to match.

### Environment variables are missing

From the project root, check that the private file exists and parses as shell assignments. The following commands display file permissions and variable names only. Run the checks without shell tracing.

```bash
stat -c '%a %n' .env
(
  set +x
  if ! bash -n .env >/dev/null 2>&1; then
    printf '%s\n' 'The private environment file did not pass the shell syntax check.'
    exit 1
  fi
  set -a
  source ./.env >/dev/null 2>&1 || exit 1
  set +a
  for name in ERP_DB_PASSWORD GOOGLE_CLIENT_ID GOOGLE_CLIENT_SECRET ERP_ADMIN_EMAILS; do
    if [[ -n ${!name:-} ]]; then
      printf '%s has a value\n' "$name"
    else
      printf '%s is empty or unset\n' "$name"
    fi
  done
)
```

An empty database password is supported by the interactive start command. An empty allowlist means matched employees get USER. OAuth needs both variables. Follow the [environment setup](../README.md#4-set-the-private-backend-environment) and relaunch Spring after edits.

### Java version mismatch

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
java -version
javac -version
(cd backend && ./mvnw --version)
```

Use your actual JDK 21 location if installed elsewhere. Verify Maven reports Java 21 in the same shell that launches the backend. The Maven distribution version is separate from the JDK version.

## Session cookies and downloads

- **Login appears to succeed but the portal returns to sign-in.** Use one hostname, `localhost`, throughout the React OAuth round trip. Check the browser's cookie flags locally without sharing cookie values. This project's HTTP localhost setup uses `ERP_SESSION_COOKIE_SECURE=false`. HTTPS uses `true`. After configuration changes, restart the backend and retry in a fresh browser session. A backend restart or 30 minutes without server activity also ends the current session.
- **Logout returns `403`.** Use the portal's **Sign out** action. It gets the CSRF header from the authenticated session status and sends it on the POST. A raw POST without that header is expected to fail while signed in.
- **No PDF for the selected month.** Check the selected employee, month and year in history. A known empty month disables the button. A direct API request for that same month returns JSON `404`. Select a month with at least one payment. If a month does have a payment, inspect the request status for expiry (`401`), authorization (`403`) or an invalid parameter (`400`).
