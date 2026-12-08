"""Render the editable academic report and append the existing design PDF."""

import argparse
import html
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
from urllib.parse import urlsplit

HERE = Path(__file__).resolve().parent
DESIGN = HERE.parent / "database-design"
BASE_NAME = "MT2026097_ESD_Project_Report"
ORDER = "01 02 03 04 05 06 07 08 09 10 11 15 16 12 13 21 14 18 27 28 19 20 17 23 22 24 25 26".split()
CONTENTS = (
    ("1", "Introduction and problem statement", "03"),
    ("2", "Technologies", "04"),
    ("3", "System architecture and API abstraction", "05"),
    ("4", "Implemented features and application screenshots", "07"),
    ("5", "Database design", "12"),
    ("6", "Google OAuth and security", "13"),
    ("7", "REST contracts and captured response examples", "14"),
    ("8", "Salary business logic", "19"),
    ("9", "Validation, exception handling and API evidence", "20"),
    ("10", "Testing and results", "22"),
    ("11", "Development challenges", "24"),
    ("12", "Limitations, future scope and conclusion", "25"),
    ("13", "Source code availability and references", "26"),
)


def page_count(path):
    output = subprocess.check_output(["pdfinfo", str(path)], text=True)
    return int(re.search(r"^Pages:\s+(\d+)$", output, re.MULTILINE)[1])


def repository_link(url):
    if not url:
        return '<span class="pending-link">Publication pending · URL to be supplied</span>'
    parts = urlsplit(url)
    if (
        parts.scheme != "https"
        or parts.netloc != "github.com"
        or not re.fullmatch(r"/[A-Za-z0-9-]+/[A-Za-z0-9_.-]+", parts.path)
        or parts.path.endswith(".git")
        or parts.query
        or parts.fragment
    ):
        raise ValueError("Provide the repository's HTTPS web address on github.com.")
    safe_url = html.escape(url, quote=True)
    return f'<a href="{safe_url}">{safe_url}</a>'


def capture(match):
    name, number, caption = (part.strip() for part in match.groups())
    path = HERE / "screenshots" / name
    if path.is_file():
        detail_classes = {"01-login.png": "login-detail", "07-november-slip.png": "slip-detail"}
        image_class = detail_classes.get(name, "")
        visual = f'<img class="{image_class}" src="{path.as_uri()}" alt="{html.escape(caption, quote=True)}">'
        origin = (
            "Live Google page. Sensitive details redacted."
            if name.startswith("02-")
            else "Isolated capture · running React and Spring Boot with synthetic data."
        )
    else:
        visual = '<div class="pending">Required screenshot pending</div>'
        origin = (
            "Supply a redacted capture from the real Google sign-in page."
            if name.startswith("02-")
            else "The isolated capture has not yet been added."
        )
    return (
        f'<figure class="evidence">{visual}<figcaption><strong>Figure {number}.</strong> '
        f'{html.escape(caption)}<span class="capture-note">{origin}</span></figcaption></figure>'
    )


def diagram(match):
    name = match[1]
    from_design = name in {"conceptual.svg", "relational.svg"}
    folder = DESIGN if from_design else HERE / "diagrams"
    return (folder / name).read_text(encoding="utf-8")


def sample(match, responses):
    key = match[1]
    response = responses.get(key)
    if response is None:
        return "<dd>Captured response pending.</dd>"
    body = response.get("body")
    fields = {
        "profile": ("employeeId", "firstName", "lastName", "departmentName", "title"),
        "summary": ("year", "month", "monthCount", "monthTotal", "yearTotal"),
        "history": ("id", "paymentDate", "amount"),
        "directory": ("employeeId", "firstName", "lastName", "departmentName"),
        "adminProfile": ("employeeId", "departmentName", "title"),
        "adminHistory": ("id", "paymentDate", "amount"),
        "forbidden": ("status", "error", "message", "path"),
    }.get(key)
    if key == "auth" and body["csrf"]["token"] != "[redacted]":
        raise ValueError("The captured session status contains an unredacted CSRF value.")
    if isinstance(body, list) and key == "departments":
        body = body[:1]
    if fields and isinstance(body, list):
        body = [{name: item[name] for name in fields} for item in body]
    elif fields and isinstance(body, dict):
        body = {name: body[name] for name in fields}
    if body is not None:
        excerpt = json.dumps(body, ensure_ascii=False, separators=(", ", ": "))
    elif "filename" in response:
        excerpt = f'{response["contentType"]} · {response["filename"]}'
    else:
        excerpt = "No response body"
    request = html.escape(f'{response["method"]} {response["path"]}')
    status = html.escape(f'{response["status"]} {response["statusText"]}')
    return f'<dt><code>{request}</code> · {status}</dt><dd><pre>{html.escape(excerpt)}</pre></dd>'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--chrome", default=shutil.which("google-chrome") or shutil.which("chromium"))
    parser.add_argument("--repository-url", help="The verified GitHub repository web URL")
    parser.add_argument("--require-final", action="store_true", help="Fail if a required screenshot or repository URL is missing")
    parser.add_argument("--no-sandbox", action="store_true", help="Use only in a constrained, isolated build environment")
    args = parser.parse_args()
    if not args.chrome:
        parser.error("Supply the path of Chrome or Chromium with --chrome.")

    config = json.loads((HERE / "report.json").read_text())
    repository = (args.repository_url if args.repository_url is not None else config["github_repository"]).rstrip("/")
    link = repository_link(repository)
    sections_dir = HERE / "sections"
    sections = {page: (sections_dir / f"{page}.html").read_text(encoding="utf-8") for page in ORDER}
    ids = {page: re.search(r'<section\b[^>]*\bid="([^"]+)"', markup)[1] for page, markup in sections.items()}
    index = {page: pos for pos, page in enumerate(ORDER, 1)}
    shot_tag = re.compile(r"<!-- shot:([a-z0-9-]+\.png)\|(\d+)\|([^\n]+?) -->")
    required_shots = {match[1] for markup in sections.values() for match in shot_tag.finditer(markup)}
    if len(required_shots) != 16:
        raise ValueError("The source must reference each of the 16 required screenshot files.")
    missing_shots = [name for name in sorted(required_shots) if not (HERE / "screenshots" / name).is_file()]
    api_capture = HERE / "screenshots" / "api-examples.json"
    responses = json.loads(api_capture.read_text())["responses"] if api_capture.is_file() else {}
    pending = (
        ([] if repository else ["verified GitHub URL"])
        + missing_shots
        + ([] if responses else ["sanitized API examples"])
    )
    if args.require_final and pending:
        parser.error("Final report is pending: " + ", ".join(pending))

    readable_pending = ["redacted live Google sign-in screenshot" if item == "02-google-sign-in.png" else item
                        for item in pending]
    notice = (
        '<div class="draft-notice"><strong>Review draft.</strong> Outstanding evidence: '
        + html.escape(", ".join(readable_pending))
        + ".</div>"
        if pending else ""
    )
    contents = ['<ol class="toc">']
    for number, title, page in CONTENTS:
        contents.append(f'<li><a href="#report-{ids[page]}"><span>{number} · {title}</span><span>{index[page]}</span></a></li>')
    contents.append(f'<li><div class="entry"><span>Appendix A · Database design report</span><span>{len(ORDER) + 1}</span></div></li></ol>')

    pages = []
    for page in ORDER:
        markup = sections[page]
        markup = markup.replace("<!-- toc -->", "\n".join(contents))
        markup = markup.replace("{{submission_date}}", html.escape(config["submission_date"]))
        markup = markup.replace("{{repository_link}}", link).replace("{{draft_notice}}", notice)
        markup = shot_tag.sub(capture, markup)
        markup = re.sub(r"<!-- sample:([A-Za-z]+) -->", lambda match: sample(match, responses), markup)
        markup = re.sub(r"<!-- diagram:([a-z-]+\.svg) -->", diagram, markup)
        markup = markup.replace(f'id="{ids[page]}"', f'id="report-{ids[page]}"', 1)
        markup = markup.replace("<section ", f'<section data-page="{index[page]:02d}" data-total="{len(ORDER)}" ', 1)
        pages.append(markup)

    style = (HERE / "style.css").read_text(encoding="utf-8")
    document = (
        '<!doctype html><html lang="en"><head><meta charset="utf-8">'
        '<title>MT2026097 · Academic ERP Project Report</title>'
        f"<style>{style}</style></head><body>{''.join(pages)}</body></html>"
    )
    appendix = DESIGN / "MT2026097_Database_Design.pdf"
    suffix = "_DRAFT" if pending else ""
    output = HERE / (BASE_NAME + suffix + ".pdf")
    with tempfile.TemporaryDirectory(prefix="esd-report-") as directory:
        work = Path(directory)
        source = work / "report.html"
        source.write_text(document, encoding="utf-8")
        main_pdf = work / "main.pdf"
        merged = work / "merged.pdf"
        command = [
            args.chrome, "--headless", "--disable-gpu", "--disable-background-networking", "--no-first-run",
            f"--user-data-dir={work / 'profile'}", "--no-pdf-header-footer", f"--print-to-pdf={main_pdf}",
        ]
        if args.no_sandbox:
            command.append("--no-sandbox")
        command.append(source.as_uri())
        subprocess.run(command, timeout=90, check=True)
        if page_count(main_pdf) != len(ORDER):
            extracted = subprocess.check_output(["pdftotext", "-layout", str(main_pdf), "-"], text=True)
            page_map = [
                f'{position}: {re.findall(r"[0-9]{2} / [0-9]{2}", page) or ["continued"]}'
                for position, page in enumerate(extracted.rstrip("\f").split("\f"), 1)
            ]
            raise ValueError("A main section spilled across pages. Footer labels: " + ", ".join(page_map))
        from pypdf import PdfReader, PdfWriter

        writer = PdfWriter()
        writer.append(main_pdf)
        for number, title, page in CONTENTS:
            writer.add_outline_item(title=f"{number} · {title}", page_number=index[page] - 1)
        writer.append(appendix, outline_item="Appendix A · Database design report")
        writer.add_metadata({
            "/Title": "Academic ERP — Employee View Salary History",
            "/Author": "Siddhesh Pawade",
            "/Subject": "Enterprise Software Development (CSE513B) · MT2026097",
        })
        writer.write(merged)
        writer.close()
        if page_count(merged) != len(ORDER) + page_count(appendix):
            raise ValueError("Unexpected page count after appending the database design.")
        reader = PdfReader(merged)
        targets = {name.lstrip("/"): reader.get_destination_page_number(dest) + 1
                   for name, dest in reader.named_destinations.items()}
        if any(targets.get(f"report-{ids[page]}") != index[page] for _, _, page in CONTENTS):
            raise ValueError("A main report contents link is missing or points to the wrong page.")
        appendix_reader = PdfReader(appendix)
        if any(
            targets.get(name.lstrip("/")) != len(ORDER) + appendix_reader.get_destination_page_number(dest) + 1
            for name, dest in appendix_reader.named_destinations.items()
        ):
            raise ValueError("An appendix navigation destination did not survive the merge.")
        if repository:
            active_urls = subprocess.check_output(["pdfinfo", "-url", str(merged)], text=True)
            linked_pages = {int(line.split()[0]) for line in active_urls.splitlines() if repository in line}
            if linked_pages != {1, index["26"]}:
                raise ValueError("The merged PDF did not retain the cover and repository page hyperlinks.")
        shutil.copyfile(merged, output)

    print(output)
    if pending:
        print("Pending:", ", ".join(pending))


if __name__ == "__main__":
    main()
