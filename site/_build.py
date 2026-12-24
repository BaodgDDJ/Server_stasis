#!/usr/bin/env python3
"""Build the static, multilingual Server Stasis landing page.

Usage:
    python site/_build.py

No third-party packages and no network access are required. Translations live in
site/i18n/<locale>.json; edit the template/assets then run this script again.
English is emitted at site/index.html; every other locale gets its own directory.
"""
from __future__ import annotations

import html
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent
TEMPLATE = ROOT / "_template.html"
I18N = ROOT / "i18n"
SITE_BASE = "https://baodgddj.github.io/Server_stasis/"

# locale code -> (output relative path, native name, BCP-47 lang, Open Graph locale)
LOCALES = {
    "en": ("index.html", "English", "en", "en_US"),
    "zh-CN": ("zh-CN/index.html", "简体中文", "zh-CN", "zh_CN"),
    "zh-TW": ("zh-TW/index.html", "繁體中文", "zh-TW", "zh_TW"),
    "ja": ("ja/index.html", "日本語", "ja", "ja_JP"),
    "ko": ("ko/index.html", "한국어", "ko", "ko_KR"),
    "es": ("es/index.html", "Español", "es", "es_ES"),
}

KEY_PATTERN = re.compile(r"\{\{\s*([A-Za-z0-9_.-]+)\s*\}\}")
TAG_PATTERN = re.compile(r"</?([a-zA-Z][a-zA-Z0-9]*)\b[^>]*>")
PLACEHOLDER_PATTERN = re.compile(r"\{[a-zA-Z0-9_]+\}")
ALLOWED_INLINE = ("code", "strong", "em")


def load_translations() -> dict[str, dict[str, str]]:
    result = {}
    for code in LOCALES:
        path = I18N / f"{code}.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        if not isinstance(data, dict) or not all(isinstance(k, str) and isinstance(v, str) and v.strip() for k, v in data.items()):
            raise SystemExit(f"{path}: expected a flat object of non-empty strings")
        result[code] = data
    base = result["en"]
    for code, data in result.items():
        if set(data) != set(base):
            raise SystemExit(f"{code}: key mismatch: missing={sorted(set(base) - set(data))}, extra={sorted(set(data) - set(base))}")
        for key, source in base.items():
            target = data[key]
            if sorted(PLACEHOLDER_PATTERN.findall(source)) != sorted(PLACEHOLDER_PATTERN.findall(target)):
                raise SystemExit(f"{code}: placeholder mismatch in {key}: {source!r} vs {target!r}")
            if TAG_PATTERN.findall(source) != TAG_PATTERN.findall(target):
                raise SystemExit(f"{code}: inline tag mismatch in {key}: {source!r} vs {target!r}")
    return result


def safe_text(value: str) -> str:
    """Escape every value; only a whitelist of inline formatting is restored."""
    escaped = html.escape(value, quote=True)
    for tag in ALLOWED_INLINE:
        escaped = escaped.replace(f"&lt;{tag}&gt;", f"<{tag}>").replace(f"&lt;/{tag}&gt;", f"</{tag}>")
    return escaped


def relative_href(current: str, target: str) -> str:
    if current == "en":
        return "./" if target == "en" else f"{target}/"
    if target == "en":
        return "../"
    if target == current:
        return "./"
    return f"../{target}/"


def main() -> None:
    check_only = "--check" in sys.argv[1:]
    translations = load_translations()
    template = TEMPLATE.read_text(encoding="utf-8")
    base_url = SITE_BASE if SITE_BASE.endswith("/") else SITE_BASE + "/"
    og_image = base_url + "assets/og-cover.png"
    outputs = []
    stale = []

    for code, (out_rel, native_name, lang, og_locale) in LOCALES.items():
        rendered = dict(translations[code])
        rendered.update(
            locale=code,
            lang=lang,
            root="" if code == "en" else "../",
            canonical=base_url if code == "en" else base_url + code + "/",
            og_image=og_image,
            og_locale=og_locale,
            current_language=native_name,
        )
        options = []
        for other, (_, other_native, other_lang, _) in LOCALES.items():
            current = ' class="is-current" aria-current="page"' if other == code else ""
            options.append(
                f'<a href="{relative_href(code, other)}" lang="{other_lang}" hreflang="{other_lang}" data-locale="{other}"{current}>{other_native}</a>'
            )
        rendered["language_options"] = "\n            ".join(options)
        alternates = []
        for other, (_, _, other_lang, _) in LOCALES.items():
            href = base_url if other == "en" else base_url + other + "/"
            alternates.append(f'<link rel="alternate" hreflang="{other_lang}" href="{href}">')
        alternates.append(f'<link rel="alternate" hreflang="x-default" href="{base_url}">')
        rendered["alternate_links"] = "\n  ".join(alternates)
        rendered["og_alternate_locales"] = "\n  ".join(
            f'<meta property="og:locale:alternate" content="{other_og}">'
            for other, (_, _, _, other_og) in LOCALES.items()
            if other != code
        )

        raw_values = {"language_options", "alternate_links", "og_alternate_locales"}

        def replace(match: re.Match[str]) -> str:
            key = match.group(1)
            if key not in rendered:
                raise SystemExit(f"{code}: template references unknown value {{{{{key}}}}}")
            return rendered[key] if key in raw_values else safe_text(rendered[key])

        output = KEY_PATTERN.sub(replace, template)
        if re.search(r"\{\{\s*[A-Za-z0-9_.-]+\s*\}\}", output):
            raise SystemExit(f"{code}: unresolved template placeholder remains")
        destination = ROOT / out_rel
        destination.parent.mkdir(parents=True, exist_ok=True)
        if check_only:
            if not destination.exists() or destination.read_text(encoding="utf-8") != output:
                stale.append(out_rel)
        else:
            destination.write_text(output, encoding="utf-8", newline="\n")
        outputs.append((code, out_rel, len(output.encode("utf-8")), len(translations[code])))

    if check_only:
        if stale:
            raise SystemExit("Generated pages are missing or stale: " + ", ".join(stale) + ". Run `python site/_build.py` and commit the result.")
        print(f"OK: all {len(outputs)} generated pages are in sync with the template and dictionaries.")
        return
    for code, path, size, keys in outputs:
        print(f"{code:5} -> {path:<20} {size:>6} bytes, {keys} strings")
    print(f"Built {len(outputs)} localized pages from {len(translations['en'])} keys.")


if __name__ == "__main__":
    main()
