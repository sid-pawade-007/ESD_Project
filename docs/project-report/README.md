# Editable project report

**Enterprise Software Development (CSE513B) · Siddhesh Pawade · MT2026097**

The report covers Academic ERP Human Resources use case 4.3, Employee View Salary History. The current [review draft](MT2026097_ESD_Project_Report_DRAFT.pdf) has 28 main A4 pages and the 11-page database design appendix. The [standalone database design PDF](../database-design/MT2026097_Database_Design.pdf) remains the second submission file. The [verified project ZIP](../../MT2026097_ESD_Project.zip) remains the source backup.

| Editable material | Purpose |
| --- | --- |
| `sections/*.html` and `style.css` | Cover, contents, report text, feature figures, code examples and A4 layout. |
| `report.json` | Submission date and verified GitHub repository URL. The draft uses its preparation date. Adjust it if the actual submission date differs. |
| `diagrams/*.svg` | Vector system architecture, API abstraction and OAuth sequence. The conceptual diagram is shared with the standalone design report. |
| [screenshots](screenshots/) | Original browser captures, the rendered downloaded November PDF and sanitized HTTP observations. |
| `build.py` and `requirements-report.txt` | Repeatable PDF rendering, contents navigation, and appendix assembly. |

## Evidence and finalization

The report uses genuine browser captures from the running latest React and Spring Boot application with a private synthetic H2 fixture. The application code was unchanged. Local fixture sessions permit the employee and administrator paths to be exercised without accessing personal accounts or the installed database. The Google-hosted page is a separate manual capture. The [screenshot checklist](screenshots/README.md) identifies it and gives the redaction steps.

The project source is ready to publish to a repository you create. Follow the [GitHub publication guide](github-publication.md) and provide the actual repository browser URL after checking evaluator access. Add the real URL to `report.json` under `github_repository`. The builder places the same clickable URL on the cover and source-code page.

## Rebuild

Use Chrome or Chromium, Python 3 with a temporary virtual environment, and the Poppler tools `pdfinfo` and `pdftotext`. The typesetting uses IBM Plex Sans and IBM Plex Mono with fallbacks. The temporary environment installs only the report's PDF assembly dependency. [pypdf PDF merging](https://pypdf.readthedocs.io/en/latest/user/merging-pdfs.html)

From the project root, build the review copy.

```bash
report_env=$(mktemp -d)
python3 -m venv "$report_env"
"$report_env/bin/python" -m pip install -r docs/project-report/requirements-report.txt
"$report_env/bin/python" docs/project-report/build.py
```

After adding the redacted Google screenshot and the verified GitHub URL, build the final `MT2026097_ESD_Project_Report.pdf` in this directory.

```bash
"$report_env/bin/python" docs/project-report/build.py --require-final
```

Open the cover and source-code hyperlinks, inspect the inserted screenshot at print size, and confirm Appendix A starts at PDF page 29. The separate database design report keeps its own page numbering and original file. Submit the final project report and standalone database design PDF as separate files.
