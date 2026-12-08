# 5–10 minute demonstration

**MT2026097 · Academic ERP · Employee View Salary History**

## Before the timer starts

- Start MySQL, Spring Boot and Vite using the [routine startup commands](../README.md#start-the-local-application). Open `http://localhost:5173`. Keep DevTools **Network** available to show status codes. Leave the database and its account mappings as configured.
- Use the registered USER and ADMIN Google accounts in separate browser profiles or sign out between roles. Check the fixture IDs and periods before the viva. This guide uses original examples EMP001 (USER), EMP002 (ADMIN) and EMP003 (no history). Use the equivalent IDs if your mappings differ.
- The original EMP001 fixture has two November 2026 disbursements on 27 Nov 2026. Their amounts are ₹50,000.00 and ₹1,250.75. The November sum is ₹51,250.75 and the complete 2026 sum is ₹1,49,750.75. February 2026 is an example unpaid month. If amounts differ in your demo, use the actual rows as the expected result.
- Open the [database design PDF](database-design/MT2026097_Database_Design.pdf) and [feature-change guide](feature-modification-guide.md) for questions after the walkthrough.

## Run of show

| Time | Action | What to say |
| --- | --- | --- |
| 0:00–0:45 | Open the portal signed out. Run the signed-out API command below. Choose **Continue with Google** with the USER account. | “Salary data requires a server session. Google verifies the identity and my backend matches it to a registered employee.” |
| 0:45–1:30 | Open **My profile**. Show the employee ID, department and designation. Return to **Overview**. | “The employee ID comes from the signed-in principal. It scopes each USER API read.” |
| 1:30–2:30 | Show the latest paid month default. Select November 2026 and show the monthly total, number of disbursements and annual total. Then choose February 2026 and show the zero monthly amount and disabled PDF. | “Monthly and calendar-year amounts sum different date ranges of actual payments. The selected month updates automatically.” |
| 2:30–3:45 | Open **Salary history**, select year 2026 and month November, and select **Apply filters**. Show both rows, change **Sort by date** and reapply. Show **2 transactions** and ₹51,250.75. Use the slip controls to select November 2026 and download. | “Each disbursement has its own ID. The two payments remain separate in the table and A4 slip, with an exact total.” |
| 3:45–4:30 | Try the USER exception requests below. Select **Sign out** and show the logout status. | “The ADMIN request is forbidden. An invalid period is rejected before querying the salary rows. Sign-out uses a CSRF-protected POST.” |
| 4:30–5:30 | Sign in with the separate ADMIN account. Go to **Employee directory**. Search by a demo employee's ID or name, select a department and click **Search**. | “The backend assigns the role from the administrator allowlist after matching the employee. Search uses the employee table and joins its department.” |
| 5:30–6:30 | Open the USER's record from the directory as ADMIN and show their profile and November history. Download the November slip. | “ADMIN can read the selected employee. The Spring Security route check runs before the employee-targeted read.” |
| 6:30–8:00 | Show the empty directory search and EMP003's empty history. Run the unknown employee probe and sign out. | “A valid query with no rows returns an empty list. A nonexistent employee produces 404. The same app database account stays read-only.” |
| 8:00–9:30 | Show the prepared unregistered-account case and the result of the idle-session check if available. Point to two FK paths and a feature-change example. | “These are separate failure cases. One never established an ERP session. The other lost a previously valid session.” |

## Safe HTTP checks

Run the terminal command from any shell. It sends no authentication and prints only the status.

```bash
curl --silent --show-error --output /dev/null --write-out '%{http_code}\n' \
  'http://localhost:5173/api/employee/salary/history'
```

Expect `401` while the backend and proxy are running. For authenticated checks, use the browser's console on the portal. The browser supplies its session cookie automatically. The examples print only HTTP status codes and never display token, cookie or response body values.

As **USER**, run:

```js
await Promise.all([
  fetch('/api/admin/employees').then(response => response.status),
  fetch('/api/admin/employees/EMP002/salary/slip?year=2026&month=11').then(response => response.status),
  fetch('/api/employee/salary/history?year=2026&month=13').then(response => response.status),
  fetch('/api/employee/salary/history?year=999').then(response => response.status),
  fetch('/api/employee/salary/history?year=2026&month=2').then(response => response.status),
  fetch('/api/employee/salary/slip?year=2026&month=2').then(response => response.status),
])
```

Expect `[403, 403, 400, 400, 200, 404]` with the original data. The February history response is an empty list. A direct request for the absent slip returns `404` even though the UI has already disabled its download.

As **ADMIN**, run:

```js
await Promise.all([
  fetch('/api/admin/employees/EMP404/salary/history').then(response => response.status),
  fetch('/api/admin/employees/EMP003/salary/history').then(response => response.status),
  fetch('/api/admin/employees?q=no-such-employee-demo').then(response => response.status),
])
```

Expect `[404, 200, 200]` when EMP404 is absent and the literal search term has no matches. Show the two empty results through the portal. Adjust the examples if the fixture differs.

**Logout check for either role.** Run `await fetch('/api/auth/logout', { method: 'POST' }).then(response => response.status)` in the portal. This deliberately omits the CSRF header and should return `403` while still signed in. Then choose **Sign out**, observe `204` in **Network**, and run `await fetch('/api/auth/me').then(response => response.status)`. Expect `401`.

## Rehearse these longer checks separately

- **Unregistered Google account.** Use a separate eligible Gmail or Workspace account whose email is absent from `Employees`. Complete the Google step. The ERP callback should return to `/login?error` and `/api/auth/me` should give `401`. If Google itself denies consent, the backend employee-matching check has not been demonstrated. Use the synthetic OIDC test as a separate explanation when a third account is unavailable.
- **Session expiration.** In a separate browser profile, sign in at least 30 minutes before the demo and leave it without any requests to the backend. After the timeout, navigate to a protected page or run a protected fetch from that profile. Expect `401` and a sign-in prompt after the React app makes a protected call. Prepare this before the timer because a normal 30-minute wait does not fit the demo.

Both live role sign-ins and the original October slip were confirmed in Phase 8. The revised interface and slip formatting were verified on isolated fixtures. Rehearse the revised November flow, actual unregistered Google callback and full browser idle timeout locally before presenting them as live verification. [Exception checklist](exception-flow-checklist.md) · [Progress and test evidence](../PROGRESS.md)
