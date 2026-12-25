#!/usr/bin/env python3
"""Import the fan-made Live2D "Ellen Joe" model ZIP into ASCII-only Android assets.

The source archive uses CJK/emoji file names and 4096px textures. Android assets and
WebView URLs are much happier with ASCII names, so this importer:

1. Validates every ZIP entry (Zip Slip, backslash paths, symlinks, absolute paths).
2. Extracts only the known model files under a normalized, ASCII directory tree.
3. Rewrites `model3.json` (Moc, Textures, Physics, DisplayInfo, Expressions, Motions).
4. Writes three model manifests (1024 / 2048 / 4096 texture tiers).
5. Generates downscaled 1024px and 2048px PNG textures next to the original 4096px set.
6. Copies the `鲨鱼妹.png` preview as `fallback.png` and keeps the terms/credits.

Requirements: Python 3.9+, `javac`/`java` (JDK 17+, for the texture downscaler) or Pillow.
Usage:
    python3 scripts/live2d/import_ellen_joe.py \
        --zip "/path/live2d_mode Ellen Joe.zip" \
        --out app/src/main/assets/live2d/ellen_joe
"""
from __future__ import annotations

import argparse
import json
import posixpath
import shutil
import stat
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

ROOT_ASCII = "ellen_joe"
MAX_ENTRY_BYTES = 64 * 1024 * 1024  # 64 MB per member: plenty for 4K textures, blocks zip bombs

# Original (CJK) -> normalized relative path inside ellen_joe/.
EXPRESSIONS = {
    "black.exp3.json": "expressions/black.exp3.json",
    "red.exp3.json": "expressions/red.exp3.json",
    "shock.exp3.json": "expressions/shock.exp3.json",
    "shou.exp3.json": "expressions/shou.exp3.json",
    "shuiyin.exp3.json": "expressions/shuiyin.exp3.json",
    "tang.exp3.json": "expressions/tang.exp3.json",
}
MOTIONS = {
    "idle.motion3.json": "motions/idle.motion3.json",
    "idle2.motion3.json": "motions/idle2.motion3.json",
}
TEXTURES = ["texture_00.png", "texture_01.png", "texture_02.png"]
SINGLE_FILES = {
    "*.moc3": "model.moc3",
    "*.physics3.json": "model.physics3.json",
    "*.cdi3.json": "model.cdi3.json",
    "items_pinned_to_model.json": "items_pinned_to_model.json",
    "鲨鱼妹.png": "fallback.png",
    "*.txt": "TERMS.txt",
}
TIERS = (1024, 2048, 4096)


class ImportError_(RuntimeError):
    """Raised when the archive is missing a required member or looks unsafe."""


def _safe_member_path(name: str) -> str:
    """Normalize a ZIP member name and reject traversal / odd separators."""
    if not name or "\x00" in name:
        raise ImportError_(f"empty or NUL path in archive: {name!r}")
    normalized = name.replace("\\", "/")
    if normalized.startswith("/") or (len(normalized) > 1 and normalized[1] == ":"):
        raise ImportError_(f"absolute path in archive: {name!r}")
    parts = [p for p in normalized.split("/") if p not in ("", ".")]
    if any(p == ".." for p in parts):
        raise ImportError_(f"path traversal in archive: {name!r}")
    return "/".join(parts)


def _is_symlink(info: zipfile.ZipInfo) -> bool:
    mode = (info.external_attr >> 16) & 0o170000
    return stat.S_ISLNK(mode)


def _collect_members(zf: zipfile.ZipFile) -> dict[str, zipfile.ZipInfo]:
    """Map normalized member path -> ZipInfo, rejecting unsafe entries."""
    members: dict[str, zipfile.ZipInfo] = {}
    for info in zf.infolist():
        if info.is_dir():
            continue
        if _is_symlink(info):
            raise ImportError_(f"symlink entry rejected: {info.filename!r}")
        if info.file_size > MAX_ENTRY_BYTES:
            raise ImportError_(f"entry too large ({info.file_size} bytes): {info.filename!r}")
        safe = _safe_member_path(info.filename)
        if safe in members:
            raise ImportError_(f"duplicate member: {safe!r}")
        members[safe] = info
    return members


def _basename_map(members: dict[str, zipfile.ZipInfo]) -> dict[str, str]:
    """Basename -> full member path; ambiguous basenames fail loudly."""
    result: dict[str, str] = {}
    for path in members:
        base = posixpath.basename(path)
        if base in result and result[base] != path:
            raise ImportError_(f"ambiguous archive entry name: {base!r}")
        result[base] = path
    return result


def _write_member(zf: zipfile.ZipFile, info: zipfile.ZipInfo, dest: Path) -> None:
    """Extract a single member ensuring the resolved destination stays under dest root."""
    dest.parent.mkdir(parents=True, exist_ok=True)
    root = dest.parent.resolve()
    resolved = dest.resolve()
    if resolved != root and root not in resolved.parents:
        raise ImportError_(f"destination escapes output root: {dest}")
    with zf.open(info) as src, open(dest, "wb") as out:
        shutil.copyfileobj(src, out, length=1024 * 1024)


def _rewrite_manifest(model_json: dict, tier: int) -> dict:
    """Rewrite a model3.json to the normalized ASCII layout for a texture tier."""
    refs = model_json.get("FileReferences")
    if not isinstance(refs, dict):
        raise ImportError_("model3.json has no FileReferences object")
    out = json.loads(json.dumps(model_json))  # deep copy, keeps unknown fields
    out_refs = out["FileReferences"]
    out_refs["Moc"] = "model.moc3"
    out_refs["Textures"] = [f"textures/{tier}/{name}" for name in TEXTURES]
    out_refs["Physics"] = "model.physics3.json"
    out_refs["DisplayInfo"] = "model.cdi3.json"
    out_refs["Expressions"] = [
        {"Name": Path(src).stem.replace(".exp3", ""), "File": dst}
        for src, dst in EXPRESSIONS.items()
    ]
    # VTube Studio exports motions under the empty group name; Cubism Web and
    # pixi-live2d-display expect the standard "Idle" group.
    out_refs["Motions"] = {
        "Idle": [{"File": dst} for dst in MOTIONS.values()]
    }
    return out


def _downscale_with_pillow(src: Path, dest: Path, size: int) -> bool:
    try:
        from PIL import Image  # type: ignore
    except Exception:
        return False
    dest.parent.mkdir(parents=True, exist_ok=True)
    with Image.open(src) as img:
        img = img.convert("RGBA")
        resized = img.resize((size, size), Image.LANCZOS)
        resized.save(dest, format="PNG", optimize=True)
    return True


def _downscale_with_java(src: Path, dest: Path, size: int, work_dir: Path) -> None:
    """Fallback downscaler using JDK ImageIO (requires `java`/`javac` on PATH)."""
    helper = Path(__file__).with_name("TextureDownscale.java")
    classes = work_dir / "classes"
    classes.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["javac", "-d", str(classes), str(helper)],
        check=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    dest.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["java", "-cp", str(classes), "TextureDownscale", str(src), str(dest), str(size)],
        check=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )


def _downscale_textures(out_dir: Path, tiers: tuple[int, ...]) -> None:
    with tempfile.TemporaryDirectory(prefix="ellenjoe-tex-") as tmp:
        work = Path(tmp)
        for name in TEXTURES:
            src = out_dir / "textures" / "4096" / name
            if not src.is_file():
                raise ImportError_(f"missing extracted texture: {src}")
            for tier in tiers:
                if tier == 4096:
                    continue
                dest = out_dir / "textures" / str(tier) / name
                if not _downscale_with_pillow(src, dest, tier):
                    _downscale_with_java(src, dest, tier, work)


def _extract(zip_path: Path, out_dir: Path) -> dict[str, zipfile.ZipInfo]:
    if not zip_path.is_file():
        raise ImportError_(f"ZIP not found: {zip_path}")
    if out_dir.exists():
        # Recreate only our own output directory; never delete arbitrary parents.
        if out_dir.name != ROOT_ASCII and out_dir.parent.name != "live2d":
            raise ImportError_(f"refusing to replace unexpected output directory: {out_dir}")
        shutil.rmtree(out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    with zipfile.ZipFile(zip_path) as zf:
        members = _collect_members(zf)
        by_base = _basename_map(members)

        required = list(EXPRESSIONS) + list(MOTIONS) + list(TEXTURES) + [
            "items_pinned_to_model.json", "鲨鱼妹.png",
        ]
        missing = [name for name in required if name not in by_base]
        model_basenames = [base for base in by_base if base.endswith(".model3.json")]
        if not model_basenames:
            missing.append("*.model3.json")

        # CJK-prefixed single files: resolve each by suffix/pattern instead of exact name.
        resolved_single: dict[str, str] = {}
        for pattern, dst_rel in SINGLE_FILES.items():
            if pattern.startswith("*."):
                suffix = pattern[1:]
                matches = [base for base in by_base if base.endswith(suffix)]
            elif "*" in pattern:
                import fnmatch
                matches = [base for base in by_base if fnmatch.fnmatch(base, pattern)]
            else:
                matches = [pattern] if pattern in by_base else []
            if len(matches) != 1:
                missing.append(f"{pattern} (found {len(matches)})")
            else:
                resolved_single[dst_rel] = matches[0]
        if missing:
            raise ImportError_(f"archive is missing/ambiguous files: {', '.join(missing)}")
        model_basename = model_basenames[0]

        for src_name, dst_rel in EXPRESSIONS.items():
            _write_member(zf, members[by_base[src_name]], out_dir / dst_rel)
        for src_name, dst_rel in MOTIONS.items():
            _write_member(zf, members[by_base[src_name]], out_dir / dst_rel)
        for dst_rel, src_name in resolved_single.items():
            _write_member(zf, members[by_base[src_name]], out_dir / dst_rel)
        for name in TEXTURES:
            _write_member(zf, members[by_base[name]], out_dir / "textures" / "4096" / name)

        with zf.open(members[by_base[model_basename]]) as src:
            model_json = json.loads(src.read().decode("utf-8-sig"))

        manifests = {
            1024: "model3.1024.json",
            2048: "model3.json",
            4096: "model3.4096.json",
        }
        for tier, filename in manifests.items():
            rewritten = _rewrite_manifest(model_json, tier)
            (out_dir / filename).write_text(
                json.dumps(rewritten, ensure_ascii=False, indent=2) + "\n",
                encoding="utf-8",
            )
    return members


def import_zip(zip_path: Path, out_dir: Path) -> None:
    _extract(zip_path, out_dir)
    _downscale_textures(out_dir, TIERS)
    notice = (
        "Ellen Joe Live2D fan model — embedded with attribution.\n"
        "Original model artist: 神宫凉子 (self-funded free fan model).\n"
        "Character: Ellen Joe © miHoYo / HoYoverse (Zenless Zone Zero).\n"
        "Terms in TERMS.txt: personal entertainment only; no commercial use, resale,\n"
        "redistribution, or modification; livestreams allowed without monetization.\n"
        "Bundled SDK pieces: Live2D Cubism Core (Live2D Inc. license), pixi.js (MIT),\n"
        "pixi-live2d-display (MIT). See assets/live2d/NOTICE.md.\n"
    )
    (out_dir / "NOTICE.txt").write_text(notice, encoding="utf-8")
    print(f"Imported Live2D assets into {out_dir}")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--zip", required=True, type=Path, help="path to live2d_mode Ellen Joe.zip")
    parser.add_argument(
        "--out",
        type=Path,
        default=Path("app/src/main/assets/live2d") / ROOT_ASCII,
        help="output directory (default: app/src/main/assets/live2d/ellen_joe)",
    )
    args = parser.parse_args(argv)
    try:
        import_zip(args.zip.resolve(), args.out.resolve())
    except ImportError_ as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 2
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
