# Exception-flow checklist for the viva

Start the portal with the [local launch commands](../README.md#start-the-local-application). Use browser DevTools **Network** to show each response status. Open API paths on `http://localhost:5173` so requests use the same session as the React portal. Use a private browser window for signed-out checks. Adjust the example employee IDs and months if your demo records differ.

| Check | Demonstrate | Expected result |
| --- | --- | --- |
| Signed-out salary access | Open `/api/employee/salary/history` and `/api/employee/salary/slip?year=2026&month=10` before signing in. | Both return `401`. No salary data or PDF is returned. |
| USER on an ADMIN endpoint | Sign in with the registered USER account. Open `/api/admin/employees`. | `403`. |
| USER targeting a different employee | As USER, open `/api/admin/employees/EMP002/salary/history` and `/api/admin/employees/EMP002/salary/slip?year=2026&month=10`. Then add `?employeeId=EMP002` to `/api/employee/salary/history`. | Both ADMIN requests return `403`. The employee request still returns only the signed-in employee's history. |
| Invalid period | As USER, request `/api/employee/salary/history?year=2026&month=13`, then `/api/employee/salary/history?year=999`. | Both return `400` with a validation message. |
| Unknown employee | As ADMIN, open `/api/admin/employees/EMP404/salary/history` with an ID absent from the database. | `404`. |
| Employee with no history | As ADMIN, open the record for `EMP003` or another employee with no payments. | History returns `200` with `[]`. The portal shows zero transactions and explains why the PDF is unavailable. |
| Valid month with no payments | As USER, select an unpaid month in **Salary overview**, then filter **Salary history** for the same month and year. | The overview shows a ₹0.00 monthly total and zero payments. The filtered history returns `200` with `[]`. The PDF button is disabled for that period. |
| Direct request for a missing slip | As USER, open `/api/employee/salary/slip?year=2026&month=2` if February has no payments. | `404` with a JSON message. |
| Empty directory search | As ADMIN, search the directory for a term that matches no employee. | `200` with `[]`. The portal shows **No employees match your search**. |
| CSRF-protected logout | While signed in, run `fetch('/api/auth/logout', { method: 'POST' }).then(response => response.status)` in the portal's console. Then use **Sign out** in the portal and revisit `/api/auth/me`. | The headerless POST returns `403` and the session stays active. **Sign out** returns `204`. The next authenticated API request returns `401`. |
| Expired session | Leave a signed-in browser idle for 30 minutes without API activity. Then open **Salary history** or another protected page. | The API returns `401` and the portal prompts you to sign in again. |
| Unregistered Google identity | In a private window, use an eligible Google test account whose email is absent from `Employees`. Complete the Google prompt. | The callback returns to the portal with a generic sign-in error. `/api/auth/me` returns `401`. |

For a successful flow, compare the overview with the filtered history and the downloaded PDF for a paid month. Confirm that the history count matches the disbursement rows and that the three totals agree. The original November 2026 employee fixture has two payments, ₹50,000.00 and ₹1,250.75, for a total of ₹51,250.75.

The backend checks the session role before reaching a controller. The employee controller takes its employee ID from the signed-in principal. Validation, access denial and missing records produce the expected `4xx` responses. Valid searches and history queries with no results return `200` with empty arrays. See the [REST API documentation](api-documentation.md) for the request and response formats.
