"""Build the submission PDF from the editable design source and project SQL."""

import argparse
import html
from pathlib import Path
import re
import shutil
import subprocess
import tempfile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--chrome", default=shutil.which("google-chrome") or shutil.which("chromium"))
    parser.add_argument("--no-sandbox", action="store_true", help="Use only in an isolated environment that blocks the browser sandbox")
    args = parser.parse_args()
    if not args.chrome:
        parser.error("Specify an installed Chrome or Chromium binary with --chrome.")

    source = Path(__file__).resolve().parent
    project = source.parent.parent
    document = (source / "design.html").read_text(encoding="utf-8")

    def include_sql(match):
        sql = (project / "database" / match[1]).read_text(encoding="utf-8").rstrip()
        lines = [html.escape(line) for line in sql.splitlines()]
        formatted = [
            f'<span class="comment">{line}</span>' if line.startswith("--") else line
            for line in lines
        ]
        return "<pre>" + "\n".join(formatted) + "</pre>"

    document = re.sub(r"<!-- sql:([a-z_]+\.sql) -->", include_sql, document)
    document = re.sub(
        r"<!-- diagram:([a-z]+\.svg) -->",
        lambda match: (source / match[1]).read_text(encoding="utf-8"),
        document,
    )

    output = source / "MT2026097_Database_Design.pdf"
    with tempfile.TemporaryDirectory(prefix="erp-design-", dir=source) as directory:
        work = Path(directory)
        printable = work / "print.html"
        printable.write_text(document, encoding="utf-8")
        pdf = work / output.name
        command = [
            args.chrome, "--headless", "--disable-gpu", "--disable-background-networking",
            "--no-first-run", f"--user-data-dir={work / 'profile'}",
            "--no-pdf-header-footer", f"--print-to-pdf={pdf}",
        ]
        if args.no_sandbox:
            command.append("--no-sandbox")
        command.append(printable.as_uri())
        subprocess.run(command, check=True, timeout=60)
        pdf.replace(output)

    print(output)


if __name__ == "__main__":
    main()
