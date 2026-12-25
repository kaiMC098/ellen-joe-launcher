#!/usr/bin/env python3
"""Verify the TSV dictionaries in app/src/main/assets/lang.

Checks, for every language directory:
  * every non-empty, non-comment line has a TAB and a non-empty value,
  * no key is defined twice inside the same language (later files would shadow earlier ones),
  * all languages expose the same key set as `en` (missing/extra listed),
  * no literal backslash-u escapes are broken.
Exit code 1 on any failure. Run from the repository root:
    python3 scripts/i18n/verify_tsv.py
"""
from __future__ import annotations

import os
import re
import sys

BASE = os.path.join("app", "src", "main", "assets", "lang")
LANGS = ["en", "vi", "es", "pt", "th", "zh", "fil"]
ESCAPE = re.compile(r"\\u[0-9a-fA-F]{4}")


def load(lang: str):
    root = os.path.join(BASE, lang)
    entries: dict[str, tuple[str, str, int]] = {}
    problems: list[str] = []
    for name in sorted(os.listdir(root)):
        if not name.endswith(".tsv"):
            continue
        path = os.path.join(root, name)
        with open(path, encoding="utf-8") as handle:
            for number, raw in enumerate(handle, 1):
                line = raw.rstrip("\n")
                if not line or line.startswith("#"):
                    continue
                if "\t" not in line:
                    problems.append(f"{lang}/{name}:{number}: missing TAB")
                    continue
                key, value = line.split("\t", 1)
                if not key.strip():
                    problems.append(f"{lang}/{name}:{number}: empty key")
                if not value.strip():
                    problems.append(f"{lang}/{name}:{number}: empty value for {key[:48]!r}")
                if key in entries:
                    first_file, first_line = entries[key][0], entries[key][2]
                    problems.append(
                        f"{lang}: duplicate key {key[:56]!r} at {name}:{number} "
                        f"(first at {first_file}:{first_line})"
                    )
                else:
                    entries[key] = (name, value, number)
                stripped = ESCAPE.sub("", value)
                if "\\u" in stripped:
                    problems.append(f"{lang}/{name}:{number}: malformed \\u escape for {key[:48]!r}")
    return entries, problems


def main() -> int:
    dicts = {}
    all_problems: list[str] = []
    for lang in LANGS:
        entries, problems = load(lang)
        dicts[lang] = entries
        all_problems.extend(problems)
        print(f"{lang}: {len(entries)} keys, {len(problems)} problems")
    base = set(dicts["en"])
    for lang in LANGS[1:]:
        keys = set(dicts[lang])
        missing = sorted(base - keys)
        extra = sorted(keys - base)
        if missing:
            all_problems.append(f"{lang}: missing {len(missing)} keys vs en: {missing[:8]}")
        if extra:
            all_problems.append(f"{lang}: extra {len(extra)} keys vs en: {extra[:8]}")
    for key in sorted(set().union(*[set(d) for d in dicts.values()])):
        holders = [lang for lang in LANGS if key in dicts[lang]]
        if len(holders) != len(LANGS):
            all_problems.append(f"key {key[:56]!r} only in {holders}")
    if all_problems:
        print(f"\nFAIL: {len(all_problems)} problem(s)")
        for problem in all_problems[:60]:
            print("  -", problem)
        return 1
    print(f"\nPASS: {len(base)} keys identical across {len(LANGS)} languages, no empty values or duplicates")
    return 0


if __name__ == "__main__":
    sys.exit(main())
