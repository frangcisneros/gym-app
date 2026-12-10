#!/usr/bin/env python3
"""Automated ADB UI-Automator E2E verifier for gym-app (Python 3.12 stdlib only).

Covers all 6 user flows (Onboarding, Main Panel, Exercise Compendium, Guided Routine Builder,
Active Workout, and Adaptive Scheduling/Charts/Goals), plus offline --self-test / --dry-run
verification with realistic UIAutomator XML fixtures.
"""

from __future__ import annotations

import argparse
import importlib.util
import os
import re
import shutil
import sqlite3
import subprocess
import sys
import tempfile
import time
import unicodedata
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path

from fast_dump import FastDumper
from typing import Callable

PACKAGE_ID = "com.gymapp"
MAIN_ACTIVITY = "com.gymapp/.MainActivity"
REMOTE_DUMP_PATH = "/sdcard/gym_e2e_dump.xml"
CASES_DIR = Path(__file__).resolve().parent / "cases"
WINGET_ADB_FALLBACK = (
    r"C:\Users\Francisco\AppData\Local\Microsoft\WinGet\Packages"
    r"\Google.PlatformTools_Microsoft.Winget.Source_8wekyb3d8bbwe\platform-tools\adb.exe"
)

SELECTORS: dict[str, str] = {
    # Flow 1: Onboarding
    "lang_es": r"espa[nñ]ol",
    "lang_en": r"english|ingl[eé]s",
    "open_day_mon": r"\b(lun|lunes|l)\b",
    "onboarding_continue": r"comenzar|continuar|finalizar|guardar|empezar",
    # Flow 2: Main Panel (F1.1 - F1.4)
    "top_exercises_btn": r"^ejercicios$|compendio\s+de\s+ejercicios|ejercicios",
    "hero_today_routine": r"rutina\s+de\s+hoy",
    "hero_start_cta": r"iniciar|entrenar|reanudar|continuar|entreno\s+libre|resume",
    "card_routine_groups": r"rutinas\s+y\s+agenda|grupos(\s+de\s+rutinas)?|calendario",
    "card_routine_builder": r"constructor|nueva\s+rutina|crear\s+rutina|armar\s+rutina",
    "card_history": r"historial|gr[aá]ficos",
    "card_goals": r"objetivos|metas",
    "card_settings": r"ajustes|configuraci[oó]n",
    # Flow 3: Exercise Compendium
    "search_box": r"buscar",
    "chip_chest": r"^pecho$",
    "chip_all": r"^todos$",
    "bench_press": r"press\s+de\s+banca",
    "back_squat": r"sentadilla",
    "muscle_label": r"pecho|espalda|cu[aá]driceps|piernas|hombros|tr[ií]ceps|b[ií]ceps",
    "close_btn": r"cerrar",
    # Flow 4: Guided Routine Builder
    "routine_name_field": r"nombre\s+de(\s+la)?\s+rutina|nombre",
    "muscle_triceps": r"^tr[ií]ceps$",
    "cable_fly": r"cruces\s+en\s+polea",
    "tricep_pushdown": r"extensi[oó]n\s+de\s+tr[ií]ceps|jal[oó]n\s+de\s+tr[ií]ceps",
    "next_step": r"siguiente|siguiente\s+m[uú]sculo|ordenar|continuar",
    "preset_compounds": r"compuestos\s+primero|por\s+m[uú]sculo|orden\s+autom[aá]tico",
    "move_up_btn": r"subir|arriba|mover\s+arriba",
    "save_btn": r"^guardar$|guardar\s+rutina|guardar",
    # Flow 5: Active Workout
    "live_volume_bar": r"volumen|kg|series",
    "set_type_working": r"^serie(?:\s+\d+(?:\s+de\s+\d+)?)?$",
    # Control real: toggle binario "Calent." (Marcar/Quitar calentamiento), no ciclo de 3 tipos.
    "set_type_warmup": r"calent(?:amiento)?|warmup",
    "set_type_warmup_on": r"marcar\s+calentamiento|mark\s+warmup",
    "set_type_warmup_off": r"quitar\s+calentamiento|remove\s+warmup",
    "add_set_btn": r"^\+\s*serie$|^serie\s+extra$|^agregar\s+serie$|^add\s+set$",
    "failure_toggle": r"fallo",
    "complete_set_btn": r"^completar\s+serie$|^complete\s+set$",
    "complete_and_add_btn": r"^completar\s+y\s+agregar\s+serie$|^complete\s+and\s+add\s+set$",
    "skip_rest_btn": r"saltar\s+descanso|skip\s+rest",
    "rir_chips": r"rir\s*[0-4]|borrar\s+rir",
    "rir_chip_two": r"rir\s*2",
    "rm_display": r"(?:e?1rm|\brm\b)\s*[:=]?\s*\d+|\b(?:e?1rm|rm)\b",
    "pr_badge_or_banner": r"nuevo\s+pr|\bpr\b|r[eé]cord",
    "notes_btn": r"notas?",
    "note_tag_poor_sleep": r"dorm[ií]\s+mal",
    "note_custom_input": r"nota|comentario|escrib",
    "alt_swap_btn": r"alternativa|cambiar|ocupada",
    "alt_search_or_suggestions": r"sugerencias|alternativas|buscar",
    "alt_incline_press": r"press\s+inclinado|flexiones",
    "finish_workout_btn": r"finalizar",
    "session_summary": r"resumen|volumen\s+por\s+m[uú]sculo|series",
    # Flow 6: Adaptive Scheduling, Debug Clock, Charts, Goals
    "debug_advance_day": r"avanzar\s*\+?\s*1\s*d[ií]a|simular",
    "debug_reset_clock": r"resetear|restablecer|hoy\s+real",
    "adaptive_status": r"recuperable|sin\s+descanso|imposible|atrasado|al\s+d[ií]a|descanso\s+manual|forzar",
    "manual_rest_btn": r"descanso(\s+manual)?|marcar\s+descanso",
    "chart_metrics": r"gr[aá]fico|1rm|peso\s+m[aá]x|volumen",
    "new_goal_btn": r"nuevo\s+objetivo|nueva\s+meta|agregar(\s+objetivo|\s+meta)?",
    "goal_target_field": r"series|reps|rir|objetivo",
}


# Topes de dumps por caso/flow (medidos 2026-12-10 con uiautomator ~2.3 s).
# Un caso que se dispara en lecturas es una regresion del harness, no lentitud aceptada.
MAX_CASE_DUMPS = {
    "issue_26_29": 10,
    "issue_27": 12,
    "issue_28_5b": 100,
    "issue_30_32": 80,
    "issue_31": 24,
    "issue_33": 40,
    "issue_34": 70,
    "issue_35_card": 16,
    "issue_35_warmup": 55,
    "issue_home_19": 12,
    "issue_rest_alarm": 60,
}
DEFAULT_CASE_DUMPS_CAP = 120
MAX_FLOW_DUMPS = {"workout": 60}


class DeviceGuardError(RuntimeError):
    """Raised when ADB transport or target device is missing or unauthorized (exit 2)."""

    exit_code: int = 2


def normalize_text(value: str) -> str:
    decomposed = unicodedata.normalize("NFD", value)
    stripped = "".join(ch for ch in decomposed if unicodedata.category(ch) != "Mn")
    return re.sub(r"\s+", " ", stripped).strip().lower()


def _normalize_pattern(pattern: str) -> str:
    decomposed = unicodedata.normalize("NFD", pattern)
    return "".join(ch for ch in decomposed if unicodedata.category(ch) != "Mn")


def parse_bounds(bounds_str: str) -> tuple[int, int, int, int]:
    m = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", bounds_str.strip())
    if not m:
        return (0, 0, 0, 0)
    return int(m.group(1)), int(m.group(2)), int(m.group(3)), int(m.group(4))


@dataclass
class UiNode:
    text: str
    content_desc: str
    resource_id: str
    clazz: str
    bounds: tuple[int, int, int, int]
    clickable: bool
    scrollable: bool
    checked: bool
    selected: bool
    enabled: bool
    focused: bool
    editable: bool
    parent: UiNode | None = field(default=None, repr=False)
    children: list[UiNode] = field(default_factory=list, repr=False)

    @property
    def x1(self) -> int:
        return self.bounds[0]

    @property
    def y1(self) -> int:
        return self.bounds[1]

    @property
    def x2(self) -> int:
        return self.bounds[2]

    @property
    def y2(self) -> int:
        return self.bounds[3]

    @property
    def width(self) -> int:
        return max(0, self.x2 - self.x1)

    @property
    def height(self) -> int:
        return max(0, self.y2 - self.y1)

    @property
    def area(self) -> int:
        return self.width * self.height

    @property
    def cx(self) -> int:
        return (self.x1 + self.x2) // 2

    @property
    def cy(self) -> int:
        return (self.y1 + self.y2) // 2

    def center(self) -> tuple[int, int]:
        return (self.cx, self.cy)


class UiHierarchy:
    def __init__(self, root_nodes: list[UiNode], all_nodes: list[UiNode], screen_w: int, screen_h: int) -> None:
        self.root_nodes = root_nodes
        self.all_nodes = all_nodes
        self.screen_w = max(1, screen_w)
        self.screen_h = max(1, screen_h)

    @classmethod
    def from_xml(cls, xml_text: str) -> UiHierarchy:
        if not xml_text or "<hierarchy" not in xml_text:
            raise ValueError("Empty or invalid UIAutomator XML")
        root_el = ET.fromstring(xml_text)
        all_nodes: list[UiNode] = []

        def build(el: ET.Element, parent: UiNode | None) -> UiNode | None:
            if el.tag != "node":
                return None
            attrib = el.attrib
            clazz = attrib.get("class", "")
            editable = attrib.get("editable") == "true" or "EditText" in clazz
            node = UiNode(
                text=attrib.get("text", ""),
                content_desc=attrib.get("content-desc", ""),
                resource_id=attrib.get("resource-id", ""),
                clazz=clazz,
                bounds=parse_bounds(attrib.get("bounds", "")),
                clickable=attrib.get("clickable") == "true",
                scrollable=attrib.get("scrollable") == "true",
                checked=attrib.get("checked") == "true",
                selected=attrib.get("selected") == "true",
                enabled=attrib.get("enabled", "true") == "true",
                focused=attrib.get("focused") == "true",
                editable=editable,
                parent=parent,
            )
            all_nodes.append(node)
            for child in el:
                cnode = build(child, node)
                if cnode is not None:
                    node.children.append(cnode)
            return node

        roots: list[UiNode] = []
        for child in root_el:
            n = build(child, None)
            if n is not None:
                roots.append(n)

        max_x = max((n.x2 for n in all_nodes), default=1080)
        max_y = max((n.y2 for n in all_nodes), default=2400)
        return cls(roots, all_nodes, max_x, max_y)

    def find_nodes(
        self,
        pattern: str,
        *,
        in_y_fraction: tuple[float, float] = (0.0, 1.0),
        clickable_only: bool = False,
        scrollable_only: bool = False,
        match_attr: str = "any",
    ) -> list[UiNode]:
        rx = re.compile(_normalize_pattern(pattern), re.IGNORECASE)
        y_min = in_y_fraction[0] * self.screen_h
        y_max = in_y_fraction[1] * self.screen_h
        hits: list[UiNode] = []
        for n in self.all_nodes:
            if clickable_only and not n.clickable:
                continue
            if scrollable_only and not n.scrollable:
                continue
            if not (y_min <= n.cy <= y_max):
                continue
            candidates: list[str] = []
            if match_attr in ("any", "text") and n.text:
                candidates.append(normalize_text(n.text))
            if match_attr in ("any", "content-desc") and n.content_desc:
                candidates.append(normalize_text(n.content_desc))
            if match_attr == "resource-id" and n.resource_id:
                candidates.append(n.resource_id.lower())
            if any(rx.search(c) for c in candidates):
                hits.append(n)
        return hits

    def resolve_tap_target(self, node: UiNode) -> tuple[int, int]:
        screen_area = self.screen_w * self.screen_h
        cur: UiNode | None = node
        while cur is not None:
            if cur.clickable and cur.area <= 0.85 * screen_area:
                return cur.center()
            cur = cur.parent
        return node.center()

    def find_row_inputs(self, anchor_node: UiNode, row_tolerance: int = 90) -> list[UiNode]:
        tol = min(row_tolerance, max(24, anchor_node.height // 2 + 12)) if anchor_node.height > 0 else row_tolerance
        inputs = [
            n
            for n in self.all_nodes
            if n.editable and n.enabled and abs(n.cy - anchor_node.cy) <= tol
        ]
        inputs.sort(key=lambda n: n.x1)
        return inputs

    def find_card_inputs(self, anchor_node: UiNode, min_count: int = 2) -> list[UiNode]:
        """Inputs de la card del ancla: agrupa por ancestro común y cae a bounds si Compose aplana.

        La card activa real muestra un solo set (kg y reps). No se asume fila ni índice.
        """
        inputs = [n for n in self.all_nodes if n.editable and n.enabled and n.area > 0]
        if len(inputs) <= min_count:
            inputs.sort(key=lambda n: n.x1)
            return inputs

        def common_ancestor(a: UiNode, b: UiNode) -> UiNode | None:
            chain: set[int] = set()
            cur: UiNode | None = a
            while cur is not None:
                chain.add(id(cur))
                cur = cur.parent
            cur = b
            while cur is not None:
                if id(cur) in chain:
                    return cur
                cur = cur.parent
            return None

        screen_area = self.screen_w * self.screen_h
        tight: list[UiNode] = []
        for n in inputs:
            ca = common_ancestor(anchor_node, n)
            if ca is not None and ca.area < 0.75 * screen_area:
                tight.append(n)
        if len(tight) >= min_count:
            tight.sort(key=lambda n: n.x1)
            return tight

        # Compose puede aplanar la card: elegir por cercanía de bounds al botón, nunca por índice de fila.
        near = sorted(inputs, key=lambda n: abs(n.cy - anchor_node.cy))[:min_count]
        near.sort(key=lambda n: n.x1)
        return near


def assert_no_bottom_navigation_bar(hierarchy: UiHierarchy) -> None:
    """Fails if classic 3-tab bottom NavigationBar appears in bottom 15% of screen."""
    y_thresh = 0.85 * hierarchy.screen_h
    max_bar_h = 0.4 * hierarchy.screen_h
    bottom_nodes = [
        n
        for n in hierarchy.all_nodes
        if n.width > 0 and 0 < n.height < max_bar_h and n.cy >= y_thresh
    ]
    joined = " | ".join(
        normalize_text(n.text or n.content_desc) for n in bottom_nodes if (n.text or n.content_desc)
    )
    has_entreno = bool(re.search(r"\bentreno\b", joined))
    has_historial = bool(re.search(r"\bhistorial\b", joined))
    has_ejercicios = bool(re.search(r"\bejercicios\b", joined))
    if has_entreno and has_historial and has_ejercicios:
        raise AssertionError(
            "Regression R1/F1.1: Detected legacy 3-tab bottom NavigationBar "
            f"(Entreno/Historial/Ejercicios) in bottom 15% of screen: [{joined}]"
        )
    for n in bottom_nodes:
        if "NavigationBar" in n.clazz or "BottomNavigation" in n.clazz:
            raise AssertionError(f"Regression R1/F1.1: Found bottom navigation container {n.clazz}")


class AdbClient:
    def __init__(self, adb_bin: str | None = None) -> None:
        resolved = adb_bin or shutil.which("adb")
        if not resolved and Path(WINGET_ADB_FALLBACK).is_file():
            resolved = WINGET_ADB_FALLBACK
        if not resolved:
            raise DeviceGuardError(
                "No se encontró `adb` en PATH. Instalá Android Platform-Tools o agregá `adb.exe` al PATH."
            )
        self.adb_bin = resolved
        self.serial: str | None = None

    def _run(self, args: list[str], *, check: bool = True, binary: bool = False) -> subprocess.CompletedProcess:
        cmd = [self.adb_bin]
        if self.serial and args[:1] != ["devices"] and args[:1] != ["pair"] and args[:1] != ["connect"]:
            cmd.extend(["-s", self.serial])
        cmd.extend(args)
        if binary:
            proc = subprocess.run(cmd, capture_output=True, timeout=60)
        else:
            proc = subprocess.run(
                cmd, capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=60
            )
        if check and proc.returncode != 0:
            err = proc.stderr.decode("utf-8", "replace") if binary else proc.stderr
            out = proc.stdout.decode("utf-8", "replace") if binary else proc.stdout
            raise RuntimeError(f"ADB failed ({' '.join(cmd)}): {err.strip() or out.strip()}")
        return proc

    @staticmethod
    def parse_devices_output(stdout: str) -> list[tuple[str, str, str]]:
        devices: list[tuple[str, str, str]] = []
        for raw_line in stdout.splitlines():
            line = raw_line.strip()
            if not line or line.startswith("List of devices"):
                continue
            parts = line.split(maxsplit=2)
            if len(parts) >= 2:
                devices.append((parts[0], parts[1], parts[2] if len(parts) > 2 else ""))
        return devices

    def select_device_from_list(
        self, devices: list[tuple[str, str, str]], target: str | None = None
    ) -> str:
        if target:
            matching = [d for d in devices if d[0] == target]
            if matching and matching[0][1] == "device":
                return matching[0][0]
            if matching and matching[0][1] == "unauthorized":
                raise DeviceGuardError(
                    "Dispositivo Motorola detectado pero NO autorizado (`unauthorized`). "
                    "Aceptá el diálogo 'Permitir depuración USB/inalámbrica' en la pantalla del teléfono y volvé a ejecutar."
                )
            state = matching[0][1] if matching else "ausente"
            online_serials = [d[0] for d in devices if d[1] == "device"]
            raise DeviceGuardError(
                f"Target `{target}` no está online (estado: `{state}`). Dispositivos activos: {online_serials}"
            )

        unauthorized = [d for d in devices if d[1] == "unauthorized"]
        if unauthorized and not any(d[1] == "device" for d in devices):
            raise DeviceGuardError(
                "Dispositivo Motorola detectado pero NO autorizado (`unauthorized`). "
                "Aceptá el diálogo 'Permitir depuración USB/inalámbrica' en la pantalla del teléfono y volvé a ejecutar."
            )

        online = [d for d in devices if d[1] == "device"]
        if not online:
            raise DeviceGuardError(
                "No hay ningún dispositivo ADB conectado. Conectá el Motorola por USB con Depuración USB activada, "
                "o activá Depuración inalámbrica y pasá `--target <IP:PUERTO>` "
                "(y `--pair <IP:PUERTO_EMPAREJAMIENTO> <CÓDIGO>` si es la primera vez)."
            )
        if len(online) > 1:
            if target:
                raise DeviceGuardError(
                    f"Target `{target}` no está online. Dispositivos activos: {[d[0] for d in online]}"
                )
            raise DeviceGuardError(
                f"Múltiples dispositivos ADB detectados {[d[0] for d in online]}. Especificá `--target <SERIAL|IP:PUERTO>`."
            )
        return online[0][0]

    def ensure_device(self, target: str | None, pair: tuple[str, str] | None) -> str:
        if pair:
            pair_host, pair_code = pair
            res = self._run(["pair", pair_host, pair_code], check=False)
            if res.returncode != 0:
                raise DeviceGuardError(
                    f"Falló `adb pair {pair_host} {pair_code}`: {(res.stderr or res.stdout).strip()}. "
                    "Verificá IP, puerto de emparejamiento y código de 6 dígitos en Depuración inalámbrica."
                )
        if target and re.fullmatch(r"[^:\s]+:\d+", target):
            res = self._run(["connect", target], check=False)
            out = ((res.stdout or "") + " " + (res.stderr or "")).strip()
            if res.returncode != 0 or "unable to connect" in out.lower() or "failed" in out.lower():
                raise DeviceGuardError(
                    f"No se pudo conectar a `{target}` ({out}). "
                    "Confirmá que el teléfono y la PC estén en la misma red Wi-Fi y que el puerto de Depuración inalámbrica no haya rotado."
                )

        dev_proc = self._run(["devices", "-l"])
        devices = self.parse_devices_output(dev_proc.stdout)
        self.serial = self.select_device_from_list(devices, target=target)
        return self.serial

    def install_and_launch(self, apk_path: Path, skip_install: bool, fresh: bool) -> None:
        if not skip_install:
            if not apk_path.is_file():
                raise DeviceGuardError(f"APK no encontrado en `{apk_path}`. Ejecutá `./gradlew.bat assembleDebug` primero.")
            res = self._run(["install", "-r", "-d", str(apk_path)], check=False)
            if res.returncode != 0 or "Success" not in res.stdout:
                raise RuntimeError(f"adb install failed: {res.stdout} {res.stderr}")
        if fresh:
            self._run(["shell", "pm", "clear", PACKAGE_ID])
        launch = self._run(["shell", "am", "start", "-W", "-n", MAIN_ACTIVITY])
        if "Error" in launch.stdout or "Exception" in launch.stdout:
            raise RuntimeError(f"Failed to launch {MAIN_ACTIVITY}: {launch.stdout}")

    def check_logcat_crashes(self) -> None:
        # Un adb caido NO puede terminar como PASS: sin logcat no hay veredicto.
        proc = self._run(["logcat", "-d", "-s", "AndroidRuntime:E"], check=False)
        if proc.returncode != 0:
            raise RuntimeError(
                "No se pudo leer logcat (adb/device caído): "
                + ((proc.stderr or proc.stdout or "").strip())
            )
        if "FATAL EXCEPTION" in proc.stdout and PACKAGE_ID in proc.stdout:
            raise AssertionError(f"Fatal AndroidRuntime exception for {PACKAGE_ID}:\n{proc.stdout[-1500:]}")


class UiDriver:
    def __init__(self, adb: AdbClient, artifacts_dir: Path) -> None:
        self.adb = adb
        self.artifacts_dir = artifacts_dir
        self.last_xml: str = ""
        # Metrica de velocidad: cada uiautomator dump cuesta ~2 s; se reporta al final.
        self.dump_count = 0
        self.fast_dumper: FastDumper | None = None

    def dump_hierarchy(self, retries: int = 4) -> UiHierarchy:
        self.dump_count += 1
        if self.fast_dumper is not None:
            try:
                xml = self.fast_dumper.dump()
                if xml and "<hierarchy" in xml:
                    self.last_xml = xml
                    return UiHierarchy.from_xml(xml)
            except Exception:
                pass  # fallback a uiautomator
        last_err: Exception | None = None
        for attempt in range(retries):
            use_compressed = attempt % 2 == 0
            args = ["shell", "uiautomator", "dump"]
            if use_compressed:
                args.append("--compressed")
            args.append(REMOTE_DUMP_PATH)
            dump_res = self.adb._run(args, check=False)
            combined = f"{dump_res.stdout} {dump_res.stderr}".lower()
            if dump_res.returncode == 0 and "could not get idle state" not in combined:
                cat_res = self.adb._run(["exec-out", "cat", REMOTE_DUMP_PATH], check=False)
                xml_text = cat_res.stdout
                if xml_text and "<hierarchy" in xml_text:
                    self.last_xml = xml_text
                    return UiHierarchy.from_xml(xml_text)
            last_err = RuntimeError(f"uiautomator dump attempt {attempt + 1} failed: {combined.strip()}")
            time.sleep(0.4)
        raise last_err or RuntimeError("uiautomator dump failed")

    def wait_for(self, pattern: str, timeout_s: float = 8.0, poll_s: float = 0.5, **kwargs) -> list[UiNode]:
        deadline = time.monotonic() + timeout_s
        while True:
            h = self.dump_hierarchy()
            hits = h.find_nodes(pattern, **kwargs)
            if hits:
                return hits
            if time.monotonic() >= deadline:
                raise AssertionError(f"Timed out ({timeout_s}s) waiting for pattern: /{pattern}/")
            time.sleep(poll_s)

    def wait_for_hierarchy(self, pattern: str, timeout_s: float = 8.0, poll_s: float = 0.5, **kwargs) -> tuple[UiHierarchy, list[UiNode]]:
        """Como wait_for, pero devuelve el dump que encontro el patron.

        Evita el dump extra cuando el caso necesita la jerarquia justo despues de esperar.
        """
        deadline = time.monotonic() + timeout_s
        while True:
            h = self.dump_hierarchy()
            hits = h.find_nodes(pattern, **kwargs)
            if hits:
                return h, hits
            if time.monotonic() >= deadline:
                raise AssertionError(f"Timed out ({timeout_s}s) waiting for pattern: /{pattern}/")
            time.sleep(poll_s)

    def swipe_vertical(self, down: bool = True) -> None:
        h = self.dump_hierarchy()
        x = h.screen_w // 2
        if down:
            y1, y2 = int(h.screen_h * 0.78), int(h.screen_h * 0.25)
        else:
            y1, y2 = int(h.screen_h * 0.28), int(h.screen_h * 0.78)
        self.adb._run(["shell", "input", "swipe", str(x), str(y1), str(x), str(y2), "300"])

    def tap_node(self, hierarchy: UiHierarchy, node: UiNode) -> None:
        tx, ty = hierarchy.resolve_tap_target(node)
        self.adb._run(["shell", "input", "tap", str(tx), str(ty)])
        time.sleep(0.25)

    def scroll_to_find(
        self,
        pattern: str,
        *,
        max_swipes: int = 6,
        in_y_fraction: tuple[float, float] = (0.0, 1.0),
    ) -> list[UiNode]:
        for swipe_idx in range(max_swipes + 1):
            h = self.dump_hierarchy()
            hits = h.find_nodes(pattern, in_y_fraction=in_y_fraction)
            if hits:
                return hits
            if swipe_idx < max_swipes:
                self.swipe_vertical(down=True)
        raise AssertionError(f"Could not find node matching /{pattern}/ after {max_swipes} swipes")

    def tap_text(
        self,
        pattern: str,
        *,
        timeout_s: float = 6.0,
        scroll_if_needed: bool = True,
        in_y_fraction: tuple[float, float] = (0.0, 1.0),
    ) -> UiNode:
        deadline = time.monotonic() + timeout_s
        swipes = 0
        while True:
            h = self.dump_hierarchy()
            hits = h.find_nodes(pattern, in_y_fraction=in_y_fraction)
            if hits:
                self.tap_node(h, hits[0])
                return hits[0]
            if scroll_if_needed and swipes < 6:
                self.swipe_vertical(down=True)
                swipes += 1
                continue
            if time.monotonic() >= deadline:
                raise AssertionError(f"Could not find tappable node matching /{pattern}/")
            time.sleep(0.4)

    def enter_text(self, node: UiNode, text: str, *, clear_first: bool = True, dismiss_ime: bool = True) -> None:
        h = self.dump_hierarchy()
        self.tap_node(h, node)
        if clear_first and node.text:
            self.adb._run(["shell", "input", "keyevent", "123"])  # KEYCODE_MOVE_END
            for _ in range(min(40, len(node.text) + 2)):
                self.adb._run(["shell", "input", "keyevent", "67"])  # KEYCODE_DEL
        ascii_safe = _normalize_pattern(text)
        escaped = ascii_safe.replace(" ", "%s")
        if escaped:
            self.adb._run(["shell", "input", "text", escaped])
        if dismiss_ime:
            ime = self.adb._run(["shell", "dumpsys", "input_method"], check=False)
            if "mInputShown=true" in ime.stdout:
                self.press_back()

    def press_back(self) -> None:
        self.adb._run(["shell", "input", "keyevent", "4"])
        time.sleep(0.3)

    def capture_failure(self, step_name: str) -> None:
        self.artifacts_dir.mkdir(parents=True, exist_ok=True)
        safe = re.sub(r"[^a-zA-Z0-9_-]+", "_", step_name)
        if self.last_xml:
            (self.artifacts_dir / f"fail_{safe}.xml").write_text(self.last_xml, encoding="utf-8")
        try:
            png = self.adb._run(["exec-out", "screencap", "-p"], check=False, binary=True)
            if png.returncode == 0 and png.stdout:
                (self.artifacts_dir / f"fail_{safe}.png").write_bytes(png.stdout)
        except Exception:
            pass


def reset_app(driver: UiDriver) -> None:
    """Estado determinista entre casos: pm clear, permiso, onboarding ES y Home."""
    adb = driver.adb
    # Un caso que apago la pantalla (issue_rest_alarm) no puede envenenar al siguiente:
    # sin despertar, el dump no pinta Home y el reset muere por timeout.
    adb._run(["shell", "input", "keyevent", "224"], check=False)  # KEYCODE_WAKEUP
    adb._run(["shell", "wm", "dismiss-keyguard"], check=False)
    adb._run(["shell", "pm", "clear", PACKAGE_ID])
    adb._run(
        ["shell", "pm", "grant", PACKAGE_ID, "android.permission.POST_NOTIFICATIONS"],
        check=False,
    )
    adb._run(["shell", "am", "start", "-W", "-n", MAIN_ACTIVITY])
    driver.wait_for(SELECTORS["lang_es"], timeout_s=25.0)
    driver.tap_text(SELECTORS["lang_es"], scroll_if_needed=False)
    driver.tap_text(SELECTORS["onboarding_continue"], scroll_if_needed=False)
    # 0.3.8 agrega la pantalla de telemetria despues del idioma: sin esto el reset
    # se queda esperando Home y todos los casos fallan en cascada.
    for _ in range(12):
        hierarchy = driver.dump_hierarchy()
        if hierarchy.find_nodes(SELECTORS["hero_today_routine"]):
            break
        accept = hierarchy.find_nodes(r"^aceptar$|^accept$")
        if accept:
            driver.tap_node(hierarchy, accept[0])
        time.sleep(0.6)
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=25.0)


class E2EFlowRunner:
    def __init__(self, driver: UiDriver) -> None:
        self.driver = driver
        self._session_best_kg = 0.0

    def _go_home(self) -> None:
        for _ in range(8):
            h = self.driver.dump_hierarchy()
            if h.find_nodes(SELECTORS["hero_today_routine"]):
                return
            # Pantalla de telemetria del onboarding (0.3.8): no se cierra con Back.
            accept = h.find_nodes(r"^aceptar$|^accept$")
            if accept:
                self.driver.tap_node(h, accept[0])
                time.sleep(0.6)
                continue
            self.driver.press_back()
        self.driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=8.0)

    def flow_onboarding(self) -> None:
        h = self.driver.dump_hierarchy()
        if h.find_nodes(SELECTORS["hero_today_routine"]):
            # Already completed onboarding when --fresh wasn't used
            return
        if not h.find_nodes(r"bienvenido|welcome"):
            self._go_home()
            return
        self.driver.wait_for(SELECTORS["lang_es"])
        h = self.driver.dump_hierarchy()
        assert h.find_nodes(SELECTORS["lang_en"]), "Onboarding must offer English alongside Español"
        self.driver.tap_text(SELECTORS["lang_es"], scroll_if_needed=False)
        h = self.driver.dump_hierarchy()
        assert h.find_nodes(SELECTORS["open_day_mon"]), "Onboarding must display gym open-days controls"
        self.driver.tap_text(SELECTORS["onboarding_continue"])
        self.driver.wait_for(SELECTORS["hero_today_routine"])

    def flow_main_panel(self) -> None:
        self._go_home()
        h = self.driver.dump_hierarchy()
        assert_no_bottom_navigation_bar(h)
        top_ex = h.find_nodes(SELECTORS["top_exercises_btn"], in_y_fraction=(0.0, 0.25))
        assert top_ex, "Top 'Ejercicios' button missing from top 25% of HomePanelScreen"
        assert h.find_nodes(SELECTORS["hero_today_routine"]), "Hero 'Rutina de hoy' card missing"
        for key in ("card_routine_groups", "card_routine_builder", "card_history", "card_goals", "card_settings"):
            self.driver.scroll_to_find(SELECTORS[key])
        # Open Settings and verify Settings-only content before pressing Back to Main Panel
        self.driver.tap_text(SELECTORS["card_settings"])
        self.driver.wait_for(f"{SELECTORS['debug_advance_day']}|{SELECTORS['lang_es']}")
        self.driver.press_back()
        self.driver.wait_for(SELECTORS["hero_today_routine"])

    def flow_exercises_compendium(self) -> None:
        self._go_home()
        self.driver.tap_text(SELECTORS["top_exercises_btn"], in_y_fraction=(0.0, 0.25))
        h = self.driver.dump_hierarchy()
        assert h.find_nodes(SELECTORS["muscle_label"]), "Exercise compendium must display target muscles"
        search_nodes = h.find_nodes(SELECTORS["search_box"])
        if search_nodes:
            self.driver.enter_text(search_nodes[0], "Banca")
            self.driver.wait_for(SELECTORS["bench_press"])
            h_filtered = self.driver.dump_hierarchy()
            assert not h_filtered.find_nodes(SELECTORS["back_squat"]), "Squat should be filtered out for 'Banca'"
            editable_nodes = [n for n in h_filtered.all_nodes if n.editable]
            if editable_nodes:
                self.driver.enter_text(editable_nodes[0], "")
        self.driver.tap_text(SELECTORS["chip_chest"], scroll_if_needed=False)
        self.driver.wait_for(SELECTORS["bench_press"])
        if self.driver.dump_hierarchy().find_nodes(SELECTORS["chip_all"]):
            self.driver.tap_text(SELECTORS["chip_all"], scroll_if_needed=False)
        self.driver.tap_text(SELECTORS["bench_press"])
        self.driver.wait_for(SELECTORS["close_btn"])
        h_dlg = self.driver.dump_hierarchy()
        assert h_dlg.find_nodes(SELECTORS["muscle_label"]), "ExerciseDetailDialog must display primary/secondary muscles"
        self.driver.tap_text(SELECTORS["close_btn"], scroll_if_needed=False)
        self.driver.press_back()
        self.driver.wait_for(SELECTORS["hero_today_routine"])

    def flow_guided_routine_builder(self) -> None:
        self._go_home()
        self.driver.tap_text(SELECTORS["card_routine_builder"])
        h = self.driver.dump_hierarchy()
        name_nodes = [n for n in h.all_nodes if n.editable] or h.find_nodes(SELECTORS["routine_name_field"])
        assert name_nodes, "Routine name input missing in RoutineBuilderScreen"
        self.driver.enter_text(name_nodes[0], "Push E2E")
        self.driver.tap_text(SELECTORS["chip_chest"])
        self.driver.tap_text(SELECTORS["bench_press"])
        self.driver.tap_text(SELECTORS["cable_fly"])
        self.driver.tap_text(SELECTORS["muscle_triceps"])
        self.driver.tap_text(SELECTORS["tricep_pushdown"])
        h_next = self.driver.dump_hierarchy()
        if h_next.find_nodes(SELECTORS["next_step"]):
            self.driver.tap_text(SELECTORS["next_step"])
        if self.driver.dump_hierarchy().find_nodes(SELECTORS["preset_compounds"]):
            self.driver.tap_text(SELECTORS["preset_compounds"])
        h_before = self.driver.dump_hierarchy()
        fly_before = h_before.find_nodes(SELECTORS["cable_fly"])
        up_btns = h_before.find_nodes(SELECTORS["move_up_btn"])
        if fly_before and up_btns:
            # Pick the draft-list occurrence of cable_fly closest to a reorder control
            fly_target = min(fly_before, key=lambda n: min(abs(n.cy - b.cy) for b in up_btns))
            target_up = min(up_btns, key=lambda b: abs(b.cy - fly_target.cy))
            self.driver.tap_node(h_before, target_up)
            h_after = self.driver.dump_hierarchy()
            fly_after = h_after.find_nodes(SELECTORS["cable_fly"])
            up_after = h_after.find_nodes(SELECTORS["move_up_btn"])
            fly_after_target = (
                min(fly_after, key=lambda n: min(abs(n.cy - b.cy) for b in up_after))
                if (fly_after and up_after)
                else (fly_after[-1] if fly_after else None)
            )
            assert fly_after_target is not None and fly_after_target.cy < fly_target.cy, (
                f"Manual move-up did not move exercise upward (before={fly_target.cy}, after={fly_after_target})"
            )
        self.driver.tap_text(SELECTORS["save_btn"])
        self.driver.wait_for(r"push\s+e2e|" + SELECTORS["hero_today_routine"])
        if not self.driver.dump_hierarchy().find_nodes(SELECTORS["hero_today_routine"]):
            self.driver.press_back()
            self.driver.wait_for(SELECTORS["hero_today_routine"])

    def _db_max_completed_kg(self) -> float:
        """Máximo peso completado en la DB debug (run-as), piso real para un PR."""
        try:
            adb = self.driver.adb
            if adb is None:
                return 0.0
            with tempfile.TemporaryDirectory(prefix="gym_e2e_db_") as tmp:
                base = Path(tmp) / "gymapp.db"
                for suffix in ("", "-wal", "-shm"):
                    res = adb._run(
                        ["exec-out", "run-as", PACKAGE_ID, "cat", f"databases/gymapp.db{suffix}"],
                        check=False,
                        binary=True,
                    )
                    if res.returncode == 0 and res.stdout:
                        Path(str(base) + suffix).write_bytes(res.stdout)
                if not base.is_file():
                    return 0.0
                conn = sqlite3.connect(base)
                try:
                    row = conn.execute(
                        "SELECT COALESCE(MAX(weightKg), 0) FROM workout_sets WHERE isCompleted = 1"
                    ).fetchone()
                    return float(row[0] or 0)
                finally:
                    conn.close()
        except Exception:
            return 0.0

    def _read_best_kg(self) -> float:
        """Mayor carga visible en la card (sesión anterior o sugerencia) como piso para un PR."""
        weights: list[float] = []
        for node in self.driver.dump_hierarchy().all_nodes:
            node_text = normalize_text(node.text or "")
            match = re.search(
                r"(?:ant\.|sesion ant|prev set|last session)\s*(\d+(?:[.,]\d+)?)\s*[x×]\s*\d+",
                node_text,
            )
            if match:
                weights.append(float(match.group(1).replace(",", ".")))
            suggested = re.search(r"sugerencia:\s*(\d+(?:[.,]\d+)?)\s*kg", node_text)
            if suggested:
                weights.append(float(suggested.group(1).replace(",", ".")))
        return max(weights, default=0.0)

    def _skip_rest_if_started(self, timeout_s: float = 4.0) -> bool:
        """Si tras completar aparece el panel de descanso, lo saltea. No falla si no hay descanso."""
        try:
            self.driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=timeout_s)
        except AssertionError:
            return False
        h = self.driver.dump_hierarchy()
        hits = h.find_nodes(SELECTORS["skip_rest_btn"])
        if not hits:
            return False
        self.driver.tap_node(h, hits[0])
        return True

    def _dismiss_system_dialogs(self) -> None:
        """Cierra diálogos del sistema (p. ej. permiso de notificaciones) que tapan la card."""
        h = self.driver.dump_hierarchy()
        for pattern in (r"^allow$|^permitir$", r"^wait$|^esperar$"):
            hits = h.find_nodes(pattern)
            if hits:
                self.driver.tap_node(h, hits[0])
                time.sleep(0.4)
                return

    def _log_current_set(
        self, kg: str, reps: str, rir: str = "2", mark_failure: bool = False, pr_boost: bool = False
    ) -> None:
        """Completa la card actual: 2 editables de su misma card, RIR por chip y fallo si existen."""
        self._dismiss_system_dialogs()
        h = self.driver.dump_hierarchy()
        # La rutina puede dejar calentamientos entre las series efectivas: avanzar con las
        # flechas hasta una Serie real antes de escribir kg/reps.
        for _ in range(6):
            current_labels = h.find_nodes(r"^(serie|calent\.?|warmup)\s+\d+\s+de\s+\d+$")
            if current_labels and normalize_text(current_labels[0].text).startswith("serie"):
                break
            next_nodes = h.find_nodes(r"serie\s+siguiente|next\s+set", match_attr="content-desc")
            assert next_nodes, (
                "Current card is not a working set: "
                + ", ".join(n.text for n in current_labels)
            )
            self.driver.tap_node(h, next_nodes[0])
            h = self.driver.dump_hierarchy()
        else:
            raise AssertionError(
                "No se encontró una card de Serie para escribir kg/reps: "
                + ", ".join(n.text for n in current_labels)
            )
        done_btns = h.find_nodes(SELECTORS["complete_set_btn"])
        assert done_btns, "Complete set button missing in WorkoutScreen"
        if self._session_best_kg <= 0:
            self._session_best_kg = self._read_best_kg()
        if pr_boost:
            known_weights: list[float] = []
            for node in h.all_nodes:
                node_text = normalize_text(node.text or "")
                match = re.search(
                    r"(?:ant\.|sesion ant|prev set|last session)\s*(\d+(?:[.,]\d+)?)\s*[x×]\s*\d+",
                    node_text,
                )
                if match:
                    known_weights.append(float(match.group(1).replace(",", ".")))
                suggested = re.search(r"sugerencia:\s*(\d+(?:[.,]\d+)?)\s*kg", node_text)
                if suggested:
                    known_weights.append(float(suggested.group(1).replace(",", ".")))
            # Doblar + 50 garantiza superar cualquier PR histórico aunque el hint sólo
            # muestre la última sesión (el harness no conoce el modo de carga exacto).
            db_kg = self._db_max_completed_kg()
            base_kg = max(known_weights + [self._session_best_kg, float(kg), db_kg])
            kg = str(int(base_kg + 30))
        inputs = h.find_card_inputs(done_btns[0])
        assert len(inputs) >= 2, f"Expected kg/reps inputs in current card, got {len(inputs)}"
        self.driver.enter_text(inputs[0], kg)
        self.driver.enter_text(inputs[1], reps)

        h = self.driver.dump_hierarchy()
        if h.find_nodes(SELECTORS["rir_chips"]):
            rir_targets = h.find_nodes(rf"rir\s*{re.escape(rir)}")
            if rir_targets:
                self.driver.tap_node(h, rir_targets[0])
        if mark_failure:
            h = self.driver.dump_hierarchy()
            fail_nodes = h.find_nodes(SELECTORS["failure_toggle"])
            if fail_nodes:
                self.driver.tap_node(h, fail_nodes[0])

        h = self.driver.dump_hierarchy()
        self.driver.tap_node(h, h.find_nodes(SELECTORS["complete_set_btn"])[0])
        self._skip_rest_if_started()

    def flow_active_workout(self) -> None:
        # El flow puede arrancar después de un caso que dejó Historial/Ajustes abiertos.
        self._go_home()
        self.driver.tap_text(SELECTORS["hero_start_cta"])
        h_pre = self.driver.dump_hierarchy()
        if h_pre.find_nodes(r"antes\s+de\s+arrancar|before\s+you\s+start"):
            self.driver.tap_text(r"omitir|skip", scroll_if_needed=False)
        # "volumen|kg|series" tambien aparece en HOME: esperar un control exclusivo de sesion.
        self.driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)
        self._dismiss_system_dialogs()

        # La rutina puede traer calentamientos pendientes: saltarlos para registrar series efectivas.
        h_skip_warm = self.driver.dump_hierarchy()
        skip_warmups: list[UiNode] = []
        deadline_warm = time.monotonic() + 2.0
        while time.monotonic() < deadline_warm:
            h_skip_warm = self.driver.dump_hierarchy()
            skip_warmups = h_skip_warm.find_nodes(r"saltear|skip\s+warmups?")
            if skip_warmups:
                break
            time.sleep(0.25)
        if skip_warmups:
            self.driver.tap_node(h_skip_warm, skip_warmups[0])
            self.driver.wait_for(SELECTORS["complete_set_btn"])
        self._session_best_kg = self._read_best_kg()

        # Tipo de serie: toggle binario real (Calent. on/off), sin ciclo WORKING->WARMUP->FEEDER.
        h = self.driver.dump_hierarchy()
        warm_toggles = h.find_nodes(SELECTORS["set_type_warmup_on"])
        assert warm_toggles, "Warmup toggle ('Marcar calentamiento') missing in WorkoutScreen card"
        self.driver.tap_node(h, warm_toggles[0])
        warm_off = self.driver.wait_for(SELECTORS["set_type_warmup_off"])
        h_off = self.driver.dump_hierarchy()
        off_toggles = h_off.find_nodes(SELECTORS["set_type_warmup_off"])
        assert off_toggles, "Warmup toggle did not report 'Quitar calentamiento'"
        self.driver.tap_node(h_off, off_toggles[0])
        self.driver.wait_for(SELECTORS["set_type_warmup_on"])

        prior_best = self._db_max_completed_kg()
        # 1) Serie base 80 kg x 5 para que la siguiente serie más pesada dispare PR.
        self._log_current_set("80", "5", rir="2")

        # 2) Serie PR: la carga se calcula sobre la card ya enfocada en una Serie.
        self._log_current_set("100", "8", rir="1", mark_failure=True, pr_boost=True)

        # La DB/estado puede tardar en recomponer el header: esperar las 2 series efectivas.
        vol_text = ""
        series_match: re.Match[str] | None = None
        deadline = time.monotonic() + 10.0
        while time.monotonic() < deadline:
            h_vol = self.driver.dump_hierarchy()
            vol_nodes = h_vol.find_nodes(SELECTORS["live_volume_bar"])
            vol_text = " ".join(normalize_text(n.text or n.content_desc) for n in vol_nodes)
            series_match = re.search(r"(\d+)\s+series", vol_text)
            if series_match and int(series_match.group(1)) >= 2:
                break
            time.sleep(0.5)
        assert series_match and int(series_match.group(1)) >= 2, (
            f"Expected 2 working series in header, got: [{vol_text}]"
        )
        kg_vals = []
        for raw in re.findall(r"(\d+(?:[.,]\d+)?)\s*kg", vol_text):
            if re.fullmatch(r"\d+[.,]\d{3}", raw):
                kg_vals.append(float(raw.replace(".", "").replace(",", "")))
            else:
                kg_vals.append(float(raw.replace(",", ".")))
        assert any(k >= 800 for k in kg_vals), f"Expected working volume >= 800 kg, got: [{vol_text}]"
        self.driver.wait_for(SELECTORS["rm_display"])
        if prior_best > 0:
            self.driver.wait_for(SELECTORS["pr_badge_or_banner"])

        # Rich notes
        self.driver.tap_text(SELECTORS["notes_btn"])
        self.driver.tap_text(SELECTORS["note_tag_poor_sleep"], scroll_if_needed=False)
        h_note = self.driver.dump_hierarchy()
        note_inputs = [n for n in h_note.all_nodes if n.editable]
        if note_inputs:
            self.driver.enter_text(note_inputs[0], "Nota E2E")
        self.driver.tap_text(SELECTORS["save_btn"], scroll_if_needed=False)
        # Hybrid alternative exercise swap: tomar la primera sugerencia ofrecida.
        self.driver.tap_text(SELECTORS["alt_swap_btn"])
        self.driver.wait_for(SELECTORS["alt_search_or_suggestions"])
        h_alt = self.driver.dump_hierarchy()
        title_nodes = h_alt.find_nodes(SELECTORS["alt_search_or_suggestions"])
        title_cy = title_nodes[0].cy if title_nodes else 0
        candidates = []
        for n in h_alt.all_nodes:
            if not n.clickable or n.cy <= title_cy:
                continue
            child_text = " ".join(normalize_text(c.text) for c in n.children if c.text)
            row_text = (normalize_text(n.text or "") + " " + child_text).strip()
            if not row_text or re.search(
                r"cerrar|cancelar|close|cancel|buscar|search|sugerencia", row_text
            ):
                continue
            candidates.append(n)
        assert candidates, "No alternative suggestions offered in dialog"
        self.driver.tap_node(h_alt, candidates[0])
        deadline_alt = time.monotonic() + 6.0
        while time.monotonic() < deadline_alt:
            if not self.driver.dump_hierarchy().find_nodes(SELECTORS["alt_search_or_suggestions"]):
                break
            time.sleep(0.3)
        # Finish workout & assert end-of-session summary
        self.driver.tap_text(SELECTORS["finish_workout_btn"])
        h_confirm = self.driver.dump_hierarchy()
        if h_confirm.find_nodes(SELECTORS["save_btn"]):
            self.driver.tap_text(SELECTORS["save_btn"], scroll_if_needed=False)
        self.driver.wait_for(SELECTORS["session_summary"])
        if self.driver.dump_hierarchy().find_nodes(SELECTORS["close_btn"]):
            self.driver.tap_text(SELECTORS["close_btn"], scroll_if_needed=False)
        # Post-finish: migración, "¿Actualizar rutina?" y resumen pueden aparecer con demora.
        deadline_home = time.monotonic() + 30.0
        while time.monotonic() < deadline_home:
            h_end = self.driver.dump_hierarchy()
            if h_end.find_nodes(SELECTORS["hero_today_routine"]):
                return
            if h_end.find_nodes(r"c[oó]mo\s+cargabas|cargabas\s+tus\s+pesos"):
                apply_nodes = h_end.find_nodes(r"^aplicar$")
                if apply_nodes:
                    self.driver.tap_node(h_end, apply_nodes[0])
                    continue
            if h_end.find_nodes(r"actualizar\s+rutina\?"):
                once_nodes = h_end.find_nodes(r"solo\s+por\s+esta\s+vez|just\s+this\s+time")
                if once_nodes:
                    self.driver.tap_node(h_end, once_nodes[0])
                    continue
            close_nodes = h_end.find_nodes(SELECTORS["close_btn"])
            if close_nodes:
                self.driver.tap_node(h_end, close_nodes[0])
                continue
            self.driver.press_back()
            time.sleep(0.5)
        self.driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=8.0)

    def flow_adaptive_scheduling_charts_goals(self) -> None:
        self._go_home()
        # 1. Settings debug clock (+2 days) sólo existe en builds con simulador; en prod se omite.
        self.driver.tap_text(SELECTORS["card_settings"])
        has_debug_clock = bool(self.driver.dump_hierarchy().find_nodes(SELECTORS["debug_advance_day"]))
        if has_debug_clock:
            self.driver.tap_text(SELECTORS["debug_advance_day"])
            self.driver.tap_text(SELECTORS["debug_advance_day"])
        self.driver.press_back()
        # 2. Routine groups / adaptive status + manual rest
        self.driver.tap_text(SELECTORS["card_routine_groups"])
        self.driver.wait_for(SELECTORS["adaptive_status"])
        if self.driver.dump_hierarchy().find_nodes(SELECTORS["manual_rest_btn"]):
            self.driver.tap_text(SELECTORS["manual_rest_btn"])
        self.driver.press_back()
        # 3. Reset simulated debug clock back to offset 0 (si existe).
        if has_debug_clock:
            self.driver.tap_text(SELECTORS["card_settings"])
            self.driver.wait_for(SELECTORS["debug_reset_clock"])
            self.driver.tap_text(SELECTORS["debug_reset_clock"])
            self.driver.press_back()
        # 4. History + rich note + charts
        self.driver.tap_text(SELECTORS["card_history"])
        self.driver.wait_for(SELECTORS["chart_metrics"])
        try:
            self.driver.scroll_to_find(
                rf"{SELECTORS['note_tag_poor_sleep']}|nota\s+e2e", max_swipes=6
            )
        except AssertionError:
            raise AssertionError("Saved session note not visible in HistoryScreen")
        self.driver.press_back()
        # 5. Goals creation
        self.driver.tap_text(SELECTORS["card_goals"])
        self.driver.tap_text(SELECTORS["new_goal_btn"])
        h_goal = self.driver.dump_hierarchy()
        goal_inputs = [n for n in h_goal.all_nodes if n.editable]
        if goal_inputs:
            self.driver.enter_text(goal_inputs[0], "Meta E2E")
        self.driver.tap_text(SELECTORS["save_btn"])
        self.driver.wait_for(r"meta\s+e2e|" + SELECTORS["goal_target_field"])
        self.driver.press_back()
        self.driver.wait_for(SELECTORS["hero_today_routine"])


# ---------------------------------------------------------------------------
# Offline --self-test / --dry-run fixtures & state machine (no device needed)