"""Offline summaries of existing XML reports. Python 3.9+, POSIX."""
import argparse
import json
import os
import re
import stat
import xml.etree.ElementTree as ET

LIMIT = 4 * 1024 * 1024
FAILURE_LIMIT = 20
JACOCO = re.compile(r'''<!DOCTYPE\s+report\s+PUBLIC\s+"-//JACOCO//DTD Report 1\.1//EN"\s+"report\.dtd"\s*>''')


def load(path, seen, budget):
    parts = path.split("/")
    if any(p in ("", "..") for p in parts) or not path.endswith(".xml"):
        raise ValueError("relative XML paths only")
    flags = os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK
    fd = os.open(".", flags | os.O_DIRECTORY)
    try:
        for i, part in enumerate(parts):
            child = os.open(part, flags | (os.O_DIRECTORY if i < len(parts)-1 else 0), dir_fd=fd)
            os.close(fd)
            fd = child
        info = os.fstat(fd)
        key = (info.st_dev, info.st_ino)
        if not stat.S_ISREG(info.st_mode) or key in seen:
            raise ValueError("not a unique regular file")
        seen.add(key)
        with os.fdopen(fd, "rb", closefd=False) as stream:
            raw = stream.read(min(LIMIT, budget[0])+1)
        budget[0] -= len(raw)
        if budget[0] < 0 or len(raw) > LIMIT:
            raise ValueError("size limit")
    finally:
        os.close(fd)
    text = raw.decode("utf-8-sig")
    # Reject DTDs including internal subsets, except JaCoCo's fixed declaration.
    if "\0" in text or "<!ENTITY" in text or "<!DOCTYPE" in JACOCO.sub("", text):
        raise ValueError("unsafe XML")
    if text.count("<") > 100000:
        raise ValueError("too many tags")
    return ET.fromstring(text)


def number(value):
    if not re.fullmatch("[0-9]{1,15}", value or ""):
        raise ValueError("invalid count")
    return int(value)


def parse(root):
    if root.tag in ("testsuite", "testsuites"):
        counts = dict(passed=0, failed=0, errors=0, skipped=0)
        examples, failures = [], []
        for case in root.iter("testcase"):
            status = next((name for tag, name in (("error", "errors"), ("failure", "failed"),
                                                  ("skipped", "skipped")) if case.find(tag) is not None), "passed")
            counts[status] += 1
            if status != "passed":
                entry = [status, case.get("classname", "")[:120], case.get("name", "?")[:160]]
                if len(examples) < 30:
                    examples.append(entry)
                if status in ("errors", "failed") and len(failures) < FAILURE_LIMIT:
                    failures.append(entry)
        total = sum(counts.values())
        if not total:
            raise ValueError("no test cases")
        for attr, count in (("tests", total), ("failures", counts["failed"]),
                            ("errors", counts["errors"]), ("skipped", counts["skipped"])):
            if attr in root.attrib and number(root.get(attr)) != count:
                raise ValueError("inconsistent JUnit totals")
        return {"tests": counts, "examples": examples, "_failures": failures}
    if root.tag == "coverage":
        covered, total = number(root.get("lines-covered")), number(root.get("lines-valid"))
    elif root.tag == "report":
        counters = root.findall("./counter[@type='LINE']")
        if len(counters) != 1:
            raise ValueError("no unique LINE counter")
        covered = number(counters[0].get("covered"))
        total = covered + number(counters[0].get("missed"))
    else:
        raise ValueError("unknown report")
    if covered > total:
        raise ValueError("invalid coverage")
    return {"lines": {"covered": covered, "total": total,
                      "percent": round(100 * covered / total, 2) if total else None}}


def summarize(paths, counts_only=False):
    rows, seen, budget = [], set(), [32 * 1024 * 1024]
    failures = []
    counts = dict(passed=0, failed=0, errors=0, skipped=0)
    for index, path in enumerate(paths, 1):
        try:
            row = parse(load(path, seen, budget))
        except (OSError, UnicodeError, ET.ParseError, LookupError, OverflowError):
            row = {"error": "unreadable file or invalid XML"}
        except ValueError as exc:
            row = {"error": str(exc)}
        for key, value in row.get("tests", {}).items():
            counts[key] += value
        entries = row.pop("_failures", [])
        if counts_only:
            row.pop("examples", None)
            rows.append({"report": index, **row})
        else:
            failures.extend({"report": index, "status": status, "class": cls, "name": name}
                            for status, cls, name in entries[:FAILURE_LIMIT - len(failures)])
            rows.append({"path": path, **row})
    code = int(bool(counts["failed"] or counts["errors"]))
    if sum(counts.values()) == counts["skipped"] or any("error" in row for row in rows):
        code |= 2
    result = dict(reports=rows, tests=counts if sum(counts.values()) else None,
                  coverage_available=any(r.get("lines", {}).get("total") for r in rows),
                  outcome=("pass", "fail", "partial", "fail_partial")[code], exit_code=code)
    if not counts_only:
        result["failures"] = failures
        result["failures_omitted"] = counts["failed"] + counts["errors"] - len(failures)
    return result


def literal(value):
    return chr(96) + json.dumps(value, ensure_ascii=True).replace(chr(96), r"\u0060") + chr(96)


def markdown(result):
    outcome = {"pass": "Успешно", "fail": "Есть провалы",
               "partial": "Неполные данные", "fail_partial": "Есть провалы и неполные данные"}
    lines = ["# Aether · Сводка XML", "", "Статус: " + outcome[result["outcome"]], ""]
    counts = result["tests"]
    lines.append("Нет данных о тестах." if not counts else
                 "Успешно: {passed} · Провалы: {failed} · Ошибки: {errors} · Пропуски: {skipped}".format(**counts))
    if not result["coverage_available"]:
        lines.append("\nНет данных о покрытии строк.")
    if result.get("failures"):
        lines.extend(["", "## Проваленные тесты и ошибки", ""])
        for entry in result["failures"]:
            lines.append("- #" + str(entry["report"]) + " " + entry["status"] + ": "
                         + literal(".".join(filter(None, (entry["class"], entry["name"])))))
        if result["failures_omitted"]:
            lines.append("Не показано: " + str(result["failures_omitted"]))
    for index, row in enumerate(result["reports"], 1):
        heading = "## Отчёт " + str(index)
        if "path" in row:
            heading += ": " + literal(row["path"])
        lines.extend(["", heading, ""])
        if "error" in row:
            lines.append("Не учтён: " + literal(row["error"]))
        elif "lines" in row:
            data = row["lines"]
            lines.append("Строки: {covered}/{total} ({percent}%)".format(**data) if data["total"] else "Нет измеримых строк.")
        else:
            lines.append("Успешно: {passed} · Провалы: {failed} · Ошибки: {errors} · Пропуски: {skipped}".format(**row["tests"]))
            if row.get("examples"):
                lines.append("Первые 30 неуспешных или пропущенных тестов:")
            for status, cls, name in row.get("examples", []):
                lines.append("- " + status + ": " + literal(cls + "." + name))
    return "\n".join(lines)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--json", action="store_true")
    parser.add_argument("--counts-only", action="store_true",
                        help="omit test names, class names, and report paths")
    parser.add_argument("reports", nargs="+")
    args = parser.parse_args()
    if len(args.reports) > 128:
        parser.error("128 reports maximum")
    report = summarize(args.reports, counts_only=args.counts_only)
    print(json.dumps(report, sort_keys=True) if args.json else markdown(report))
    raise SystemExit(report["exit_code"])
