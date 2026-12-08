# Salary History API

The React portal uses `http://localhost:5173` with Vite proxying the API and OAuth paths to Spring Boot. Use `http://localhost:8080` for a backend-only check with its matching callback configuration. Requests use the same-origin session cookie issued by the server. [Setup in the README](../README.md#google-oauth-for-the-local-demo)

## Sign in and sign out

Open `GET /oauth2/authorization/google` in the browser. Google redirects the browser to `GET /login/oauth2/code/google`. Spring Security validates the authorization response and ID token. The backend checks the verified Google email against the employee register and assigns one role using `ERP_ADMIN_EMAILS`. The role routes `/employee` and `/admin` lead to the session status in the backend-only demo. A rejected callback redirects to `/login?error`.

`GET /api/auth/me` returns `200` for either role and `401` when the session is missing or expired. An authenticated response has this shape.

```json
{
  "employeeId": "EMP001",
  "displayName": "Asha Sample",
  "role": "USER",
  "csrf": { "headerName": "X-CSRF-TOKEN", "token": "<csrf-token>" }
}
```

Send `POST /api/auth/logout` with the session cookie and the CSRF header name and value from that response. A successful logout returns `204` and invalidates the session. The session expires after 30 minutes of inactivity.

## Employee reads

These endpoints require `USER`. The backend takes the employee ID from the authenticated session.

| GET endpoint | Parameters | Success |
| --- | --- | --- |
| `/api/employee/profile` | None | Employee ID, first and last names, department ID and name, title, and email |
| `/api/employee/salary/summary` | Required `year`, `month` | `year`, `month`, `monthCount`, `monthTotal`, `yearTotal`, and `latestPayment` |
| `/api/employee/salary/history` | Optional `year`, `month`, `sort` | Array of payments |
| `/api/employee/salary/slip` | Required `year`, `month` | Monthly PDF attachment |

The selected calendar month and year use `payment_date`. An unpaid month has `monthCount: 0` and `monthTotal: "0.00"`. The annual total still includes any payments from other months in that year. The latest payment uses the most recent date across all periods, with ID breaking date ties. An employee with no payments has `latestPayment: null`. Each payment includes `id`, `paymentDate`, `amount`, and `description`.

## Administrator reads

These endpoints require `ADMIN`.

| GET endpoint | Parameters | Success |
| --- | --- | --- |
| `/api/admin/departments` | None | Array of `departmentId` and `name` pairs |
| `/api/admin/employees` | Optional `q`, `departmentId` | Array of employee profiles |
| `/api/admin/employees/{employeeId}` | Employee ID in path | Selected employee profile |
| `/api/admin/employees/{employeeId}/salary/history` | Employee ID in path, optional `year`, `month`, `sort` | Array of the selected employee’s payments |
| `/api/admin/employees/{employeeId}/salary/slip` | Employee ID in path, required `year`, `month` | Selected employee’s monthly PDF attachment |

The directory matches `q` case insensitively against full name, employee ID, or email as a literal substring. The supplied `q` has a 254-character limit. Omit it or leave it blank to list employees within the selected department, or across all departments if `departmentId` is absent. Supply a positive department ID to restrict the results. A search with no matches returns `[]`. Employee IDs in paths accept 1–20 ASCII letters, digits, underscores or hyphens.

## Periods, responses and errors

- Use years from 1000 through 9999 and months from 1 through 12. A month filter requires a year. History supports `sort=asc` and defaults to `desc`. Payment date and then ID determine the order.
- Amounts are two-decimal INR strings. History returns `200 []` for a valid filter with no payments. Both slip routes return `application/pdf` with a filename such as `Salary_Slip_EMP001_2026_11.pdf`.
- Slips use a printable A4 layout with employee details, the calendar period, generation date, itemized payments and an exact INR total. Dates appear as 30 Oct 2026 and amounts use Indian grouping such as ₹50,000.00. Long descriptions wrap within their columns. Each continuation page repeats the employee ID and table headings.
- The PDF embeds Noto Sans and uses separate fonts for Devanagari, Bengali, and Gujarati. Supported Indic text carries its logical Unicode value for readers that honor PDF `ActualText`. Characters outside the bundled fonts appear as `?`. [Bundled font license](../backend/src/main/resources/fonts/OFL.txt)
- `400` indicates an invalid or missing parameter. `401` means the request needs a valid session. `403` indicates insufficient authorization or a missing or invalid CSRF token on a signed-in request. `404` covers unknown employees and months without a slip. Google login initiation returns `503` when the OAuth client is unconfigured.
- The JSON error body contains `timestamp`, `status`, `error`, `message`, and `path`. A slip request can return this JSON error even when its `Accept` header requests PDF. Unexpected server failures return a generic `500` message. Sensitive API responses carry `Cache-Control` with `no-store`.
