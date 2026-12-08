# Report screenshot checklist

The filenames begin with the checklist numbers in the submission brief. The report's figure numbers include diagrams. All current PNGs use synthetic fixture data and come from the actual application, the actual downloaded PDF, or a labelled viewer of real isolated HTTP responses.

| Required capture | Report figure | Evidence |
| --- | --- | --- |
| 01 · Application login | 3 | `01-login.png` |
| 02 · Google sign-in flow | 4 | **Pending live capture.** Save the redacted image as `02-google-sign-in.png`. |
| 03 · Employee overview | 5 | `03-employee-overview.png` |
| 04 · Employee profile | 6 | `04-employee-profile.png` |
| 05 · Salary history and transaction detail | 7 | `05-employee-history.png` |
| 06 · Month, year and sort filtering | 8 | `06-history-filters.png` |
| 07 · November PDF with both payments | 9 | `07-november-slip.png`, full page from the real browser download. The report shows the payment detail. |
| 08 · Administrator dashboard | 10 | `08-admin-dashboard.png` |
| 09 · Employee directory | 11 | `09-employee-directory.png` |
| 10 · Employee search and department filter | 12 | `10-directory-filters.png` |
| 11 · Administrator employee salary history | 13 | `11-admin-salary-history.png` |
| 12 · Employee with no salary records | 14 | `12-no-salary-records.png` |
| 13 · Month with no slip | 15 | `13-no-slip.png` |
| 14 · Access denied | 18 | `14-access-denied.png`, React access-denied view. A genuine backend 403 is in the response inventory. |
| 15 · Successful API response | 20 | `15-success-api.png`, actual 200 summary response in a capture viewer. |
| 16 · Error API response | 19 | `16-error-api.png`, actual 400 invalid-month response in a capture viewer. |

## Capture the real Google page

1. Start the working local application using the existing [README setup](../../../README.md#start-the-local-application). Use the Google configuration already registered for the demo.
2. Open `http://localhost:5173` in a private browser window or sign out of the application first. Choose **Continue with Google**. Capture the browser content when Google's account chooser or application consent screen appears. Stop before entering a password or completing the redirect.
3. Select only the page content in the screenshot tool. Keep the browser address bar, browser profile controls, tabs and developer tools outside the crop. Leave the Google page heading and the application name visible if the page shows it. Use solid redaction over personal accounts, emails, names and avatars wherever present, then export a flattened PNG. Use a viewport around 1280 × 800 or larger when possible.
4. Save the PNG in this directory as `02-google-sign-in.png` or attach the redacted copy for insertion. This capture documents the provider step. Keep the live functional test outcomes separate.

`api-examples.json` stores 19 genuine loopback API observations. It contains synthetic employee data and a redacted CSRF field. Cookie, authorization header and token values were omitted. Raw fixture services and authentication material used during capture are outside these deliverables.
