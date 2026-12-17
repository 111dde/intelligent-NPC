#!/usr/bin/env python3
"""One-shot rename: ollamanpc / OllamaNpcMod -> nexusmind / NexusMindMod."""

from __future__ import annotations

import os
import shutil
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

MOVES = [
    (ROOT / "src/main/java/com/example/ollamanpc", ROOT / "src/main/java/com/example/nexusmind"),
    (ROOT / "src/test/java/com/example/ollamanpc", ROOT / "src/test/java/com/example/nexusmind"),
    (ROOT / "src/main/resources/assets/ollamanpc", ROOT / "src/main/resources/assets/nexusmind"),
]

EXTS = {".java", ".json", ".toml", ".md", ".gradle", ".properties", ".ps1", ".txt", ".mcmeta"}
SKIP_DIRS = {".git", "build", ".gradle", "run", "node_modules", "out"}


def transform(text: str) -> str:
    text = text.replace("com.example.ollamanpc", "com.example.nexusmind")
    text = text.replace("OllamaNpcMod", "NexusMindMod")
    text = text.replace("[OllamaNPC]", "[NexusMind]")
    text = text.replace('LoggerFactory.getLogger("OllamaNPC")', 'LoggerFactory.getLogger("NexusMind")')
    text = text.replace("ollamanpc", "nexusmind")
    return text


def main() -> None:
    for src, dst in MOVES:
        if not src.exists():
            print("skip missing", src.relative_to(ROOT))
            continue
        if dst.exists():
            shutil.rmtree(dst)
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.move(str(src), str(dst))
        print("moved", src.relative_to(ROOT), "->", dst.relative_to(ROOT))

    old_mod = ROOT / "src/main/java/com/example/nexusmind/OllamaNpcMod.java"
    new_mod = ROOT / "src/main/java/com/example/nexusmind/NexusMindMod.java"
    if old_mod.exists():
        old_mod.rename(new_mod)
        print("renamed OllamaNpcMod.java -> NexusMindMod.java")

    changed = 0
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            path = Path(dirpath) / name
            if path.suffix.lower() not in EXTS and name not in ("build.gradle", "settings.gradle"):
                continue
            if path.resolve() == Path(__file__).resolve():
                continue
            try:
                raw = path.read_text(encoding="utf-8")
            except (UnicodeDecodeError, OSError):
                continue
            if "ollamanpc" not in raw and "OllamaNpc" not in raw and "OllamaNPC" not in raw:
                continue
            new = transform(raw)
            if new != raw:
                path.write_text(new, encoding="utf-8", newline="\n")
                changed += 1
                print("updated", path.relative_to(ROOT))

    print("files updated:", changed)


if __name__ == "__main__":
    main()
