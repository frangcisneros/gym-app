#!/usr/bin/env python3
"""Static privacy, asset integrity, Room migration, UI layout, and APK audit for gym-app.

Python 3.12 stdlib only (zero external dependencies).
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import tempfile
import xml.etree.ElementTree as ET
from dataclasses import asdict, dataclass
from pathlib import Path

EXPECTED_GIFS: tuple[str, ...] = (
    "back_squat.gif",
    "barbell_curl.gif",
    "barbell_row.gif",
    "bench_press.gif",
    "bulgarian_split_squat.gif",
    "cable_crunch.gif",
    "cable_fly.gif",
    "calf_raise.gif",
    "chest_dips.gif",
    "db_bicep_curl.gif",
    "db_row.gif",
    "db_shoulder_press.gif",
    "deadlift.gif",
    "face_pull.gif",
    "hammer_curl.gif",
    "hanging_leg_raise.gif",
    "hip_thrust.gif",
    "incline_db_press.gif",
    "lat_pulldown.gif",
    "lateral_raise.gif",
    "leg_curl.gif",
    "leg_extension.gif",
    "leg_press.gif",
    "overhead_press.gif",
    "plank.gif",
    "pull_up.gif",
    "push_up.gif",
    "romanian_deadlift.gif",
    "seated_cable_row.gif",
    "skullcrusher.gif",
    "tricep_pushdown.gif",
    "walking_lunge.gif",
)

ALLOWED_MERGED_PERMISSIONS: frozenset[str] = frozenset(
    {"com.gymapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}
)

FORBIDDEN_GRADLE_TOKENS: tuple[str, ...] = (
    "okhttp",
    "retrofit",
    "ktor",
    "volley",
    "fuel",
    "apollo",
    "firebase",
    "crashlytics",
    "analytics",
    "telemetry",
    "amplitude",
    "mixpanel",
    "sentry",
    "flurry",
    "segment",
    "appsflyer",
    "adjust",
    "bugsnag",
    "datadog",
    "play-services-analytics",
    "play-services-measurement",
    "appcenter",
)

FORBIDDEN_SOURCE_PATTERNS: tuple[tuple[str, re.Pattern[str]], ...] = (
    ("okhttp3", re.compile(r"\bokhttp3\b")),
    ("retrofit2", re.compile(r"\bretrofit2\b")),
    ("io.ktor", re.compile(r"\bio\.ktor\b")),
    ("com.google.firebase", re.compile(r"\bcom\.google\.firebase\b")),
    ("com.google.android.gms.analytics", re.compile(r"\bcom\.google\.android\.gms\.analytics\b")),
    ("com.google.android.gms.measurement", re.compile(r"\bcom\.google\.android\.gms\.measurement\b")),
    ("com.crashlytics", re.compile(r"\bcom\.crashlytics\b")),
    ("io.sentry", re.compile(r"\bio\.sentry\b")),
    ("com.amplitude", re.compile(r"\bcom\.amplitude\b")),
    ("com.mixpanel", re.compile(r"\bcom\.mixpanel\b")),
    ("HttpURLConnection", re.compile(r"\bHttpURLConnection\b")),
    ("HttpsURLConnection", re.compile(r"\bHttpsURLConnection\b")),
    (".openConnection(", re.compile(r"\.openConnection\s*\(")),
    ("java.net.Socket", re.compile(r"\bjava\.net\.Socket\b")),
    ("ServerSocket", re.compile(r"\bServerSocket\b")),
    ("DatagramSocket", re.compile(r"\bDatagramSocket\b")),
    ("android.webkit.WebView", re.compile(r"\bandroid\.webkit\.WebView\b")),
    ("DownloadManager", re.compile(r"\bDownloadManager\b")),
    ("ConnectivityManager", re.compile(r"\bConnectivityManager\b")),
    ("remote URL literal", re.compile(r"https?://[^\s\"']+", re.IGNORECASE)),
)

# Preserves string/char literals while stripping // and /* ... */ comments.
_KOTLIN_TOKEN_RE = re.compile(
    r'"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'|//[^\n]*|/\*[\s\S]*?\*/'
)
_TOML_COMMENT_RE = re.compile(r'("(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\')|#[^\n]*')
_XML_COMMENT_RE = re.compile(r"<!--[\s\S]*?-->")
_ANDROID_NS = "{http://schemas.android.com/apk/res/android}"


@dataclass
class CheckResult:
    name: str
    status: str  # PASS | FAIL | WARN
    details: str


def strip_kotlin_comments(text: str) -> str:
    return _KOTLIN_TOKEN_RE.sub(
        lambda m: "" if m.group(0).startswith(("//", "/*")) else m.group(0), text
    )


def strip_toml_comments(text: str) -> str:
    return _TOML_COMMENT_RE.sub(lambda m: m.group(1) or "", text)


def _local_tag(tag: str) -> str:
    return tag.split("}", 1)[-1] if "}" in tag else tag


def check_source_manifest(root: Path) -> CheckResult:
    main_manifest = root / "app/src/main/AndroidManifest.xml"
    if not main_manifest.is_file():
        return CheckResult("R7 Source Manifest", "FAIL", f"Missing {main_manifest}")

    manifests = sorted((root / "app/src").glob("*/AndroidManifest.xml"))
    if main_manifest not in manifests:
        manifests.insert(0, main_manifest)

    for manifest in manifests:
        rel = manifest.relative_to(root).as_posix()
        raw = manifest.read_text(encoding="utf-8")
        try:
            tree = ET.fromstring(raw)
        except ET.ParseError as exc:
            return CheckResult("R7 Source Manifest", "FAIL", f"Invalid XML in {rel}: {exc}")

        perms = [
            el.attrib.get(f"{_ANDROID_NS}name") or el.attrib.get("name") or "<unnamed>"
            for el in tree.iter()
            if _local_tag(el.tag) in ("uses-permission", "uses-permission-sdk-23")
        ]
        if perms:
            return CheckResult("R7 Source Manifest", "FAIL", f"Found <uses-permission> in {rel}: {perms}")

        no_comments = _XML_COMMENT_RE.sub("", raw)
        for token in ("INTERNET", "ACCESS_NETWORK_STATE", "AD_ID"):
            if re.search(rf"\b{token}\b", no_comments):
                return CheckResult("R7 Source Manifest", "FAIL", f"Forbidden permission string '{token}' in {rel}")

    return CheckResult("R7 Source Manifest", "PASS", "Zero <uses-permission> tags and zero network/ad tokens.")


def check_merged_manifest(root: Path, require_apk: bool) -> CheckResult:
    merged = root / "app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml"
    if not merged.is_file():
        status = "FAIL" if require_apk else "WARN"
        return CheckResult("R7 Merged Manifest", status, f"Merged manifest not found at {merged}")

    try:
        tree = ET.fromstring(merged.read_text(encoding="utf-8"))
    except ET.ParseError as exc:
        return CheckResult("R7 Merged Manifest", "FAIL", f"Invalid XML: {exc}")

    found = [
        el.attrib.get(f"{_ANDROID_NS}name") or el.attrib.get("name") or "<unnamed>"
        for el in tree.iter()
        if _local_tag(el.tag) in ("uses-permission", "uses-permission-sdk-23")
    ]
    disallowed = [p for p in found if p not in ALLOWED_MERGED_PERMISSIONS]
    if disallowed:
        return CheckResult("R7 Merged Manifest", "FAIL", f"Disallowed merged permissions: {disallowed}")

    return CheckResult(
        "R7 Merged Manifest",
        "PASS",
        f"Verified {len(found)} merged permission(s); all in allowlist ({sorted(found)}).",
    )


def check_gradle_dependencies(root: Path) -> CheckResult:
    candidates = [
        root / "gradle/libs.versions.toml",
        root / "build.gradle.kts",
        root / "app/build.gradle.kts",
        root / "settings.gradle.kts",
    ]
    hits: list[str] = []
    checked = 0
    for path in candidates:
        if not path.is_file():
            continue
        checked += 1
        raw = path.read_text(encoding="utf-8")
        cleaned = strip_toml_comments(raw) if path.suffix == ".toml" else strip_kotlin_comments(raw)
        lowered = cleaned.lower()
        for tok in FORBIDDEN_GRADLE_TOKENS:
            if re.search(rf"(?<![a-z0-9]){re.escape(tok)}(?:[0-9]|(?![a-z0-9]))", lowered):
                hits.append(f"{path.relative_to(root)}:{tok}")
    if checked == 0:
        return CheckResult("R7 Gradle Dependencies", "FAIL", "No Gradle config files found.")
    if hits:
        return CheckResult("R7 Gradle Dependencies", "FAIL", f"Forbidden Gradle tokens: {hits}")
    return CheckResult("R7 Gradle Dependencies", "PASS", f"Audited {checked} Gradle files; 0 network/telemetry deps.")


def check_source_code(root: Path) -> CheckResult:
    src_dir = root / "app/src/main/java"
    if not src_dir.is_dir():
        return CheckResult("R7 Source Imports/APIs", "FAIL", f"Missing {src_dir}")

    files = sorted(list(src_dir.rglob("*.kt")) + list(src_dir.rglob("*.java")))
    if not files:
        return CheckResult("R7 Source Imports/APIs", "FAIL", "No Kotlin/Java files under app/src/main/java.")

    violations: list[str] = []
    for f in files:
        cleaned = strip_kotlin_comments(f.read_text(encoding="utf-8"))
        for label, rx in FORBIDDEN_SOURCE_PATTERNS:
            if rx.search(cleaned):
                violations.append(f"{f.relative_to(root)} -> {label}")
    if violations:
        return CheckResult("R7 Source Imports/APIs", "FAIL", f"Forbidden source patterns: {violations[:10]}")
    return CheckResult("R7 Source Imports/APIs", "PASS", f"Audited {len(files)} source files; 0 network/telemetry APIs or URLs.")


def check_room_migration(root: Path, mode: str) -> CheckResult:
    db_file = root / "app/src/main/java/com/gymapp/data/GymDatabase.kt"
    if not db_file.is_file():
        return CheckResult("R7 Room MIGRATION_2_3", "FAIL", f"Missing {db_file}")
    cleaned = strip_kotlin_comments(db_file.read_text(encoding="utf-8"))
    has_val = "MIGRATION_2_3" in cleaned and "Migration(2, 3)" in cleaned
    has_reg = bool(re.search(r"addMigrations\s*\([^)]*MIGRATION_2_3", cleaned))
    if has_val and has_reg:
        return CheckResult("R7 Room MIGRATION_2_3", "PASS", "MIGRATION_2_3 defined and registered on Room builder.")
    status = "FAIL" if mode == "full" else "WARN"
    return CheckResult("R7 Room MIGRATION_2_3", status, "MIGRATION_2_3 definition or addMigrations(MIGRATION_2_3) missing.")


def check_gif_assets(root: Path, mode: str) -> CheckResult:
    assets_dir = root / "app/src/main/assets/exercises"
    if not assets_dir.is_dir():
        return CheckResult("R3 Exercise GIFs & Seed", "FAIL", f"Missing {assets_dir}")

    actual_files = {p.name: p for p in assets_dir.iterdir() if p.is_file()}
    expected_set = set(EXPECTED_GIFS)
    missing = sorted(expected_set - set(actual_files))
    extra = sorted(set(actual_files) - expected_set)
    if missing or extra:
        return CheckResult("R3 Exercise GIFs & Seed", "FAIL", f"GIF mismatch missing={missing}, extra={extra}")

    bad_headers: list[str] = []
    too_small: list[str] = []
    for name in EXPECTED_GIFS:
        p = actual_files[name]
        data = p.read_bytes()
        if len(data) < 10_000:
            too_small.append(f"{name}({len(data)}B)")
        if data[:6] not in (b"GIF87a", b"GIF89a"):
            bad_headers.append(name)

    if too_small or bad_headers:
        return CheckResult(
            "R3 Exercise GIFs & Seed",
            "FAIL",
            f"Invalid GIFs: too_small={too_small}, bad_headers={bad_headers}",
        )

    seed_kt = root / "app/src/main/java/com/gymapp/data/SeedCatalog.kt"
    db_kt = root / "app/src/main/java/com/gymapp/data/GymDatabase.kt"
    if seed_kt.is_file():
        seed_src = strip_kotlin_comments(seed_kt.read_text(encoding="utf-8"))
        seed_name = "SeedCatalog.kt"
    elif mode == "pre-ui" and db_kt.is_file():
        seed_src = strip_kotlin_comments(db_kt.read_text(encoding="utf-8"))
        seed_name = "GymDatabase.kt"
    else:
        return CheckResult("R3 Exercise GIFs & Seed", "FAIL", f"Missing {seed_kt}")

    missing_slugs = [
        g[:-4] for g in EXPECTED_GIFS if not re.search(rf'"{re.escape(g[:-4])}"', seed_src)
    ]
    if missing_slugs:
        return CheckResult(
            "R3 Exercise GIFs & Seed",
            "FAIL",
            f"Slugs missing from {seed_name}: {missing_slugs}",
        )
    return CheckResult(
        "R3 Exercise GIFs & Seed",
        "PASS",
        f"32/32 valid GIF87a/89a files (>=10KB) matched 1:1 with {seed_name}.",
    )


def check_r1_ui_and_spanish(root: Path, mode: str) -> CheckResult:
    ui_dir = root / "app/src/main/java/com/gymapp/ui"
    entities_kt = root / "app/src/main/java/com/gymapp/data/Entities.kt"
    if not ui_dir.is_dir():
        return CheckResult("R1 Main Panel & Spanish UI", "FAIL", f"Missing {ui_dir}")

    issues: list[str] = []
    nav_hits: list[str] = []
    combined_ui_src: list[str] = []
    for f in sorted(ui_dir.rglob("*.kt")):
        cleaned = strip_kotlin_comments(f.read_text(encoding="utf-8"))
        combined_ui_src.append(cleaned)
        if re.search(r"\bNavigationBar(?:Item)?\s*[({]", cleaned):
            nav_hits.append(f.relative_to(ui_dir).as_posix())

    if nav_hits:
        issues.append(f"Bottom NavigationBar/NavigationBarItem present in {nav_hits}")

    for required in ("HomePanelScreen.kt", "OnboardingScreen.kt"):
        if not (ui_dir / required).is_file():
            issues.append(f"Missing {required}")

    if not entities_kt.is_file() or not re.search(
        r"language\s*:\s*AppLanguage\s*=\s*AppLanguage\.ES",
        strip_kotlin_comments(entities_kt.read_text(encoding="utf-8")),
    ):
        issues.append("UserPreferencesEntity default language != AppLanguage.ES")

    all_main_src = "\n".join(combined_ui_src)
    if entities_kt.is_file():
        all_main_src += "\n" + strip_kotlin_comments(entities_kt.read_text(encoding="utf-8"))

    required_es = ("Ejercicios", "Rutina", "Historial", "Ajustes", "Calentamiento", "Aproximación", "Fallo")
    missing_es = [tok for tok in required_es if tok not in all_main_src]
    if not ("Metas" in all_main_src or "Objetivos" in all_main_src):
        missing_es.append("Metas|Objetivos")
    if missing_es:
        issues.append(f"Missing Spanish UI markers: {missing_es}")

    if issues:
        status = "FAIL" if mode == "full" else "WARN"
        return CheckResult("R1 Main Panel & Spanish UI", status, "; ".join(issues))
    return CheckResult(
        "R1 Main Panel & Spanish UI",
        "PASS",
        "Zero NavigationBar usages; HomePanelScreen & OnboardingScreen exist; AppLanguage.ES & Spanish copy verified.",
    )


def check_apk(root: Path, require_apk: bool) -> CheckResult:
    apk = root / "app/build/outputs/apk/debug/app-debug.apk"
    if not apk.is_file():
        status = "FAIL" if require_apk else "WARN"
        return CheckResult("R8 Debug APK", status, f"APK not found at {apk}")
    size = apk.stat().st_size
    if size < 1_000_000:
        return CheckResult("R8 Debug APK", "FAIL", f"APK too small ({size} bytes < 1,000,000)")
    return CheckResult("R8 Debug APK", "PASS", f"Found {apk.relative_to(root)} ({size:,} bytes).")


def run_audit(root: Path, mode: str, require_apk: bool) -> list[CheckResult]:
    return [
        check_source_manifest(root),
        check_merged_manifest(root, require_apk),
        check_gradle_dependencies(root),
        check_source_code(root),
        check_room_migration(root, mode),
        check_gif_assets(root, mode),
        check_r1_ui_and_spanish(root, mode),
        check_apk(root, require_apk),
    ]


def _build_fixture_repo(base: Path) -> None:
    (base / "app/src/main/assets/exercises").mkdir(parents=True)
    (base / "app/src/main/java/com/gymapp/data").mkdir(parents=True)
    (base / "app/src/main/java/com/gymapp/ui").mkdir(parents=True)
    (base / "app/build/intermediates/merged_manifest/debug/processDebugMainManifest").mkdir(parents=True)
    (base / "app/build/outputs/apk/debug").mkdir(parents=True)
    (base / "gradle").mkdir(parents=True)

    (base / "app/src/main/AndroidManifest.xml").write_text(
        '<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application/></manifest>',
        encoding="utf-8",
    )
    (base / "app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml").write_text(
        '<manifest xmlns:android="http://schemas.android.com/apk/res/android">'
        '<uses-permission android:name="com.gymapp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"/>'
        '<application/></manifest>',
        encoding="utf-8",
    )
    (base / "gradle/libs.versions.toml").write_text('[libraries]\njunit = "junit:junit:4.13.2"\n', encoding="utf-8")
    (base / "app/build.gradle.kts").write_text("dependencies { implementation(libs.junit) }\n", encoding="utf-8")

    slugs = ", ".join(f'"{g[:-4]}"' for g in EXPECTED_GIFS)
    (base / "app/src/main/java/com/gymapp/data/SeedCatalog.kt").write_text(
        f"package com.gymapp.data\nobject SeedCatalog {{ val slugs = listOf({slugs}) }}\n",
        encoding="utf-8",
    )
    (base / "app/src/main/java/com/gymapp/data/GymDatabase.kt").write_text(
        "package com.gymapp.data\n"
        "class GymDatabase { val MIGRATION_2_3 = Migration(2, 3); fun b() = addMigrations(MIGRATION_2_3) }\n",
        encoding="utf-8",
    )
    (base / "app/src/main/java/com/gymapp/data/Entities.kt").write_text(
        "package com.gymapp.data\n"
        "enum class AppLanguage { ES, EN }\n"
        "data class UserPreferencesEntity(val language: AppLanguage = AppLanguage.ES)\n"
        '// "Calentamiento", "Aproximación", "Fallo"\n'
        'val labels = listOf("Calentamiento", "Aproximación", "Fallo")\n',
        encoding="utf-8",
    )
    (base / "app/src/main/java/com/gymapp/ui/HomePanelScreen.kt").write_text(
        'package com.gymapp.ui\nval s = listOf("Ejercicios", "Rutina", "Historial", "Objetivos", "Ajustes")\n',
        encoding="utf-8",
    )
    (base / "app/src/main/java/com/gymapp/ui/OnboardingScreen.kt").write_text(
        "package com.gymapp.ui\nfun OnboardingScreen() {}\n",
        encoding="utf-8",
    )
    gif_bytes = b"GIF89a" + b"\x00" * 10_000
    for g in EXPECTED_GIFS:
        (base / "app/src/main/assets/exercises" / g).write_bytes(gif_bytes)
    (base / "app/build/outputs/apk/debug/app-debug.apk").write_bytes(b"\x50\x4b\x03\x04" + b"\x00" * 1_000_100)


def run_self_tests() -> int:
    with tempfile.TemporaryDirectory(prefix="gym_static_audit_") as tmp:
        repo = Path(tmp)
        _build_fixture_repo(repo)

        # 1. Clean fixture passes full + require-apk
        res_ok = run_audit(repo, mode="full", require_apk=True)
        assert all(r.status == "PASS" for r in res_ok), f"Expected all PASS, got: {res_ok}"

        # 2. Commented URL is ignored, while real literal & multiline raw-string URL fail
        (repo / "app/src/main/java/com/gymapp/ui/OnboardingScreen.kt").write_text(
            '// https://example.com should be ignored in comment\n'
            'val url = "https://telemetry.evil.example/collect"\n',
            encoding="utf-8",
        )
        res_url = check_source_code(repo)
        assert res_url.status == "FAIL" and "remote URL literal" in res_url.details, res_url

        (repo / "app/src/main/java/com/gymapp/ui/OnboardingScreen.kt").write_text(
            'val raw = """\n  https://api.example.com/collect\n"""\n',
            encoding="utf-8",
        )
        res_raw_url = check_source_code(repo)
        assert res_raw_url.status == "FAIL" and "remote URL literal" in res_raw_url.details, res_raw_url

        # 3. Illegal merged permission & variant source manifest detected
        (repo / "app/src/debug").mkdir(parents=True, exist_ok=True)
        (repo / "app/src/debug/AndroidManifest.xml").write_text(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android">'
            '<uses-permission android:name="android.permission.INTERNET"/>'
            '</manifest>',
            encoding="utf-8",
        )
        res_var_manifest = check_source_manifest(repo)
        assert (
            res_var_manifest.status == "FAIL"
            and "debug/AndroidManifest.xml" in res_var_manifest.details
            and "android.permission.INTERNET" in res_var_manifest.details
        ), res_var_manifest

        (repo / "app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml").write_text(
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android">'
            '<uses-permission android:name="android.permission.INTERNET"/>'
            '</manifest>',
            encoding="utf-8",
        )
        res_perm = check_merged_manifest(repo, require_apk=True)
        assert res_perm.status == "FAIL" and "android.permission.INTERNET" in res_perm.details, res_perm

        # 4. Forbidden Gradle dep detected
        (repo / "gradle/libs.versions.toml").write_text('firebase = "com.google.firebase:firebase-analytics:1.0"\n', encoding="utf-8")
        res_gradle = check_gradle_dependencies(repo)
        assert res_gradle.status == "FAIL", res_gradle

        # 5. Missing/corrupt GIF detected
        (repo / "app/src/main/assets/exercises/bench_press.gif").write_bytes(b"NOTGIF" + b"\x00" * 10_000)
        res_gif = check_gif_assets(repo, mode="full")
        assert res_gif.status == "FAIL" and "bench_press.gif" in res_gif.details, res_gif

        # 6. NavigationBar trailing-lambda & ui/ subpackage regressions detected in full mode
        (repo / "app/src/main/java/com/gymapp/ui/HomePanelScreen.kt").write_text(
            'fun Home() { androidx.compose.material3.NavigationBar {\n  MyNavItems()\n} }\n',
            encoding="utf-8",
        )
        res_ui = check_r1_ui_and_spanish(repo, mode="full")
        assert res_ui.status == "FAIL" and "HomePanelScreen.kt" in res_ui.details, res_ui

        (repo / "app/src/main/java/com/gymapp/ui/HomePanelScreen.kt").write_text(
            'package com.gymapp.ui\nval s = listOf("Ejercicios", "Rutina", "Historial", "Objetivos", "Ajustes")\n',
            encoding="utf-8",
        )
        (repo / "app/src/main/java/com/gymapp/ui/components").mkdir(parents=True, exist_ok=True)
        (repo / "app/src/main/java/com/gymapp/ui/components/Nav.kt").write_text(
            'package com.gymapp.ui.components\nfun Nav() { NavigationBar(modifier = M) {} }\n',
            encoding="utf-8",
        )
        res_sub_ui = check_r1_ui_and_spanish(repo, mode="full")
        assert res_sub_ui.status == "FAIL" and "components/Nav.kt" in res_sub_ui.details, res_sub_ui

    print("[SELF-TEST PASS] All positive & negative static/asset audit checks verified.")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Static, privacy, asset, and UI audit for gym-app.")
    parser.add_argument(
        "--project-root",
        type=Path,
        default=Path(__file__).resolve().parents[2],
        help="Root directory of gym-app repository",
    )
    parser.add_argument("--mode", choices=("pre-ui", "full"), default="full", help="Audit strictness mode")
    parser.add_argument("--require-apk", action="store_true", help="Fail if debug APK or merged manifest is missing")
    parser.add_argument("--json-out", type=Path, default=None, help="Optional JSON report output path")
    parser.add_argument("--self-test", action="store_true", help="Run offline positive/negative self-tests")
    args = parser.parse_args()

    if args.self_test:
        return run_self_tests()

    results = run_audit(args.project_root.resolve(), args.mode, args.require_apk)
    for r in results:
        print(f"[{r.status}] {r.name}: {r.details}")

    if args.json_out is not None:
        args.json_out.parent.mkdir(parents=True, exist_ok=True)
        payload = {
            "mode": args.mode,
            "require_apk": args.require_apk,
            "passed": not any(r.status == "FAIL" for r in results),
            "checks": [asdict(r) for r in results],
        }
        args.json_out.write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")

    return 1 if any(r.status == "FAIL" for r in results) else 0


if __name__ == "__main__":
    sys.exit(main())
