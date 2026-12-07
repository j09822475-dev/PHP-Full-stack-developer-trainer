#!/usr/bin/env python3
"""Runs every `code_output` question through the real interpreter and checks
that the option marked correct matches the actual output.

PHP snippets run with `php`, JS/TS-free snippets (lang "js") with `node`.
Questions tagged "no-run" (e.g. they need a newer PHP than installed) are skipped.

Usage: python3 tools/verify_code_output.py [content_dir]
"""
import json
import pathlib
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
content_dir = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "app/src/main/assets/content"

RUNNERS = {"php": (["php"], ".php"), "js": (["node"], ".js")}

failures, checked, skipped = [], 0, 0
for path in sorted(content_dir.glob("*.json")):
    data = json.loads(path.read_text(encoding="utf-8"))
    for q in data.get("questions", []):
        if q["type"] != "code_output":
            continue
        lang = q.get("lang", "php")
        if "no-run" in q.get("tags", []) or lang not in RUNNERS:
            skipped += 1
            continue
        cmd, ext = RUNNERS[lang]
        with tempfile.NamedTemporaryFile("w", suffix=ext, delete=False) as f:
            f.write(q["code"])
            src = f.name
        proc = subprocess.run(cmd + [src], capture_output=True, text=True, timeout=30)
        actual = (proc.stdout + proc.stderr).strip()
        expected = q["options"][q["correct"][0]]["en"].strip()
        checked += 1
        if actual != expected:
            failures.append(f"{path.name}/{q['id']}:\n  expected: {expected!r}\n  actual:   {actual!r}")

print(f"checked {checked}, skipped {skipped}")
if failures:
    print("\n".join(failures))
    sys.exit(1)
