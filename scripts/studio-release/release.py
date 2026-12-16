#!/usr/bin/env python3
"""Read-only, offline release notes for a local Git repository."""
import argparse
import json
import os
import re
import subprocess
import sys
import unicodedata

GROUPS = {"breaking": "Несовместимые изменения", "feat": "Новые возможности",
          "fix": "Исправления", "perf": "Производительность", "docs": "Документация",
          "test": "Тесты", "other": "Прочее"}


def git(*args):
    env = dict(os.environ, GIT_TERMINAL_PROMPT="0", GIT_NO_LAZY_FETCH="1",
               GIT_ALLOW_PROTOCOL="", GIT_OPTIONAL_LOCKS="0")
    result = subprocess.run(["git", "--no-pager", *args], env=env,
                            stdin=subprocess.DEVNULL, capture_output=True, timeout=30)
    if result.returncode:
        raise ValueError("Проверьте локальный репозиторий, ревизии и полноту истории.")
    return result.stdout


def resolve(ref):
    if not ref or ref.startswith("-") or ".." in ref or ":" in ref:
        raise ValueError("Укажите одну локальную ревизию, а не диапазон или параметр.")
    return git("rev-parse", "--verify", "--end-of-options", ref + "^{commit}").decode().strip()


def classify(subject):
    match = re.match(r"^([a-z]+)(?:\(([^()]*)\))?(!)?:\s+(.+)$", subject, re.I)
    if not match:
        return "other", subject
    kind, scope, breaking, title = match.groups()
    category = "breaking" if breaking else kind.lower()
    if category not in GROUPS:
        return "other", subject
    return category, (scope + ": " if scope else "") + title


def report(base, target):
    start, end = resolve(base), resolve(target)
    git("merge-base", "--is-ancestor", start, end)
    history = git("log", "--no-show-signature", "--no-merges", "--topo-order",
                  "--reverse", "--format=%H%x00%s", start + ".." + end, "--")
    groups = {key: [] for key in GROUPS}
    for line in history.split(b"\n"):
        if not line:
            continue
        sha, subject = line.split(b"\x00", 1)
        title = "".join(c if not unicodedata.category(c).startswith("C") else " "
                        for c in subject.decode("utf-8", "replace"))
        category, title = classify(title)
        groups[category].append({"sha": sha.decode(), "title": title})
    delta = git("diff", "--no-ext-diff", "--no-textconv", "--no-renames",
                "--numstat", "-z", start, end, "--")
    count = added = removed = binary = tests = 0
    for entry in delta.split(b"\0"):
        if not entry:
            continue
        a, b, name = entry.split(b"\t", 2)
        count += 1
        if a == b"-":
            binary += 1
        else:
            added += int(a)
            removed += int(b)
        if re.search(rb"(^|/)(tests?|androidTest)/|(^|/)test_[^/]+$|Test\.kt$|\.test\.", name):
            tests += 1
    return {"schema": 1, "base": start, "target": end,
            "shallow": git("rev-parse", "--is-shallow-repository").strip() == b"true",
            "files": count, "insertions": added, "deletions": removed,
            "binary_files": binary, "test_paths_changed": tests,
            "tests_run": None, "groups": groups}


def markdown(data):
    lines = ["# Изменения", "", data["base"][:12] + " → " + data["target"][:12], "",
             "Файлов: {files} · +{insertions} / −{deletions} · бинарных: {binary_files}".format(**data),
             "Тестовых путей по именам: {test_paths_changed}. Тесты не запускались.".format(**data)]
    if data["shallow"]:
        lines += ["", "Неполная история Git: часть коммитов может отсутствовать."]
    for key, items in data["groups"].items():
        if items:
            lines += ["", "## " + GROUPS[key], ""]
            for item in items:
                title = "".join(c if c.isalnum() or c.isspace() or not c.isascii()
                                else chr(92) + c for c in item["title"])
                lines.append("- " + title + " (" + item["sha"][:12] + ")")
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("base", help="Предыдущий тег или коммит (исключается)")
    parser.add_argument("target", nargs="?", default="HEAD")
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    try:
        data = report(args.base, args.target)
    except (ValueError, OSError, subprocess.TimeoutExpired) as exc:
        print("Ошибка:", str(exc) if isinstance(exc, ValueError) else "Git недоступен или истекло время.", file=sys.stderr)
        return 2
    print(json.dumps(data, ensure_ascii=False, indent=2) if args.json else markdown(data))
    return 0


if __name__ == "__main__":
    sys.exit(main())
