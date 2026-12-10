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
# ---------------------------------------------------------------------------

def _xml_wrap(body: str) -> str:
    return f'<?xml version="1.0" encoding="UTF-8" standalone="yes" ?><hierarchy rotation="0">{body}</hierarchy>'


_MOCK_SCREENS: dict[str, str] = {
    "onboarding": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Bienvenido a GymApp" bounds="[60,180][1020,260]" />'
        '<node class="android.view.View" clickable="true" bounds="[60,340][500,460]">'
        '  <node text="Español" bounds="[100,370][460,430]" /></node>'
        '<node class="android.view.View" clickable="true" bounds="[540,340][1020,460]">'
        '  <node text="English" bounds="[580,370][980,430]" /></node>'
        '<node text="Lun" clickable="true" bounds="[60,540][170,620]" />'
        '<node text="Comenzar" clickable="true" bounds="[60,2100][1020,2240]" />'
        "</node>"
    ),
    "home": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node class="android.view.View" clickable="true" bounds="[700,110][1030,220]">'
        '  <node text="Ejercicios" bounds="[730,135][1000,195]" /></node>'
        '<node class="android.view.View" clickable="true" bounds="[48,280][1032,760]">'
        '  <node text="Rutina de hoy: Push" bounds="[80,320][960,400]" />'
        '  <node text="Iniciar" clickable="true" bounds="[80,620][440,720]" /></node>'
        '<node text="Grupos de rutinas" clickable="true" bounds="[48,800][520,1040]" />'
        '<node text="Constructor de rutinas" clickable="true" bounds="[560,800][1032,1040]" />'
        '<node text="Historial y Gráficos" clickable="true" bounds="[48,1080][520,1320]" />'
        '<node text="Objetivos" clickable="true" bounds="[560,1080][1032,1320]" />'
        '<node text="Ajustes" clickable="true" bounds="[48,1360][1032,1560]" />'
        "</node>"
    ),
    "home_illegal_nav": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Rutina de hoy" bounds="[80,320][960,400]" />'
        '<node class="android.view.View" bounds="[0,2180][1080,2400]">'
        '  <node text="Entreno" clickable="true" bounds="[40,2210][340,2370]" />'
        '  <node text="Historial" clickable="true" bounds="[370,2210][700,2370]" />'
        '  <node text="Ejercicios" clickable="true" bounds="[730,2210][1040,2370]" />'
        "</node></node>"
    ),
    "exercises": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node class="android.widget.EditText" text="" content-desc="Buscar ejercicio" editable="true" bounds="[48,140][1032,250]" />'
        '<node text="Todos" clickable="true" bounds="[48,280][230,360]" />'
        '<node text="Pecho" clickable="true" bounds="[250,280][450,360]" />'
        '<node text="Press de Banca (Barra) · Pecho · Tríceps" clickable="true" bounds="[48,420][1032,560]" />'
        '<node text="Sentadilla (Barra) · Cuádriceps · Glúteos" clickable="true" bounds="[48,580][1032,720]" />'
        "</node>"
    ),
    "exercises_filtered_banca": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node class="android.widget.EditText" text="Banca" content-desc="Buscar" editable="true" bounds="[48,140][1032,250]" />'
        '<node text="Todos" clickable="true" bounds="[48,280][230,360]" />'
        '<node text="Pecho" clickable="true" bounds="[250,280][450,360]" />'
        '<node text="Press de Banca (Barra) · Pecho · Tríceps" clickable="true" bounds="[48,420][1032,560]" />'
        "</node>"
    ),
    "exercise_detail": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Press de Banca (Barra)" bounds="[80,400][980,480]" />'
        '<node text="Primarios: Pecho · Secundarios: Tríceps, Hombros" bounds="[80,520][980,620]" />'
        '<node text="Cerrar" clickable="true" bounds="[700,1800][980,1900]" />'
        "</node>"
    ),
    "builder_initial": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node class="android.widget.EditText" text="" content-desc="Nombre de la rutina" editable="true" bounds="[48,140][1032,240]" />'
        '<node text="Pecho" clickable="true" bounds="[48,280][260,360]" />'
        '<node text="Tríceps" clickable="true" bounds="[280,280][520,360]" />'
        '<node text="Press de Banca (Barra)" clickable="true" bounds="[48,420][1032,520]" />'
        '<node text="Cruces en Polea" clickable="true" bounds="[48,540][1032,640]" />'
        '<node text="Extensión de Tríceps en Polea" clickable="true" bounds="[48,660][1032,760]" />'
        '<node text="Compuestos primero" clickable="true" bounds="[48,820][520,900]" />'
        '<node text="Cruces en Polea" bounds="[80,1080][760,1160]" />'
        '<node content-desc="Subir" clickable="true" bounds="[860,1070][960,1170]" />'
        '<node text="Guardar" clickable="true" bounds="[60,2120][1020,2240]" />'
        "</node>"
    ),
    "builder_reordered": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node class="android.widget.EditText" text="Push E2E" editable="true" bounds="[48,140][1032,240]" />'
        '<node text="Cruces en Polea" bounds="[80,960][760,1040]" />'
        '<node content-desc="Subir" clickable="true" bounds="[860,950][960,1050]" />'
        '<node text="Guardar" clickable="true" bounds="[60,2120][1020,2240]" />'
        "</node>"
    ),
    "workout_notes": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Dormí mal" clickable="true" bounds="[80,500][380,580]" />'
        '<node class="android.widget.EditText" text="" editable="true" bounds="[80,640][1000,820]" />'
        '<node text="Guardar" clickable="true" bounds="[700,900][980,990]" />'
        "</node>"
    ),
    "workout_alt": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Sugerencias alternativas" bounds="[80,400][980,480]" />'
        '<node text="Press Inclinado con Mancuernas" clickable="true" bounds="[80,520][980,620]" />'
        "</node>"
    ),
    "workout_swapped": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Volumen: 1200 kg · 2 series · Pecho" bounds="[48,140][1032,220]" />'
        '<node text="Press Inclinado con Mancuernas" bounds="[48,260][980,340]" />'
        '<node text="Finalizar" clickable="true" bounds="[60,2120][1020,2240]" />'
        "</node>"
    ),
    "workout_summary": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Resumen · Volumen por músculo · 1200 kg · 2 series" bounds="[80,500][980,640]" />'
        '<node text="Cerrar" clickable="true" bounds="[700,1700][980,1800]" />'
        "</node>"
    ),
    "settings": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Ajustes" bounds="[48,140][500,220]" />'
        '<node text="Español" clickable="true" bounds="[48,260][500,340]" />'
        '<node text="Avanzar +1 día" clickable="true" bounds="[48,400][520,490]" />'
        '<node text="Resetear" clickable="true" bounds="[560,400][1020,490]" />'
        "</node>"
    ),
    "groups": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Recuperable sin descanso" bounds="[48,260][1000,360]" />'
        '<node text="Marcar descanso manual" clickable="true" bounds="[48,420][620,510]" />'
        "</node>"
    ),
    "history": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Gráfico · 1RM est. · Peso máx · Volumen" bounds="[48,200][1020,300]" />'
        '<node text="Dormí mal · Nota E2E" bounds="[48,700][1020,820]" />'
        "</node>"
    ),
    "goals": _xml_wrap(
        '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
        '<node text="Nuevo objetivo" clickable="true" bounds="[48,240][520,330]" />'
        '<node class="android.widget.EditText" text="" editable="true" bounds="[48,420][1000,520]" />'
        '<node text="Meta E2E · 3 series" bounds="[48,600][1000,690]" />'
        '<node text="Guardar" clickable="true" bounds="[60,2100][1020,2220]" />'
        "</node>"
    ),
}


class _MockUiDriver(UiDriver):
    """Offline mock driver simulating screen transitions across all 6 E2E flows."""

    def __init__(self, artifacts_dir: Path) -> None:
        self.adb = None  # type: ignore[assignment]
        self.artifacts_dir = artifacts_dir
        self.last_xml = ""
        self.screen = "onboarding"
        self.stack: list[str] = []
        self.actions: list[str] = []
        self.visited_screens: list[str] = ["onboarding"]
        self.debug_offset_days = 0
        self.visited_set_types: list[str] = ["Serie"]
        # Card única real: un set visible a la vez (kg + reps), no filas múltiples.
        self.workout_sets: list[dict[str, object]] = [self._blank_set() for _ in range(3)]
        self.workout_set_idx = 0
        self.workout_resting = False
        self.workout_vol_kg = 0
        self.workout_completed_working = 0
        self.workout_best_kg = 0.0
        self.workout_best_e1rm = 0.0
        self.workout_pr = False

    @staticmethod
    def _blank_set() -> dict[str, object]:
        return {"set_type": "Serie", "kg": "0", "reps": "0", "rir": None, "fallo": False, "done": False}

    def _render_workout_xml(self) -> str:
        nodes = [
            '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">',
            f'<node text="Volumen: {self.workout_vol_kg} kg · {self.workout_completed_working} series · Pecho" bounds="[48,140][1032,220]" />',
            '<node content-desc="Nota" clickable="true" bounds="[760,120][860,220]" />',
            '<node content-desc="Alternativa" clickable="true" bounds="[870,120][960,220]" />',
            '<node text="Finalizar" clickable="true" bounds="[900,240][1032,320]" />',
        ]
        if self.workout_best_e1rm > 0:
            nodes.append(f'<node text="RM auto {self.workout_best_e1rm:.0f} kg" bounds="[48,240][600,310]" />')
        if self.workout_pr:
            nodes.append(
                '<node text="¡Nuevo Récord en Press de Banca! 100 kg (1RM 127 kg)" bounds="[48,330][1032,410]" />'
            )
        if self.workout_resting:
            nodes.append('<node text="DESCANSO" bounds="[300,740][780,800]" />')
            nodes.append('<node text="00:90" bounds="[300,820][780,940]" />')
            nodes.append('<node text="Saltar descanso" clickable="true" bounds="[60,1900][1020,2000]" />')
            nodes.append("</node>")
            return _xml_wrap("".join(nodes))

        current = self.workout_sets[self.workout_set_idx]
        working = current["set_type"] == "Serie"
        position = (
            f"Serie {self.workout_set_idx + 1} de {len(self.workout_sets)}"
            if working
            else f"Calent. {self.workout_set_idx + 1} de {len(self.workout_sets)}"
        )
        warm_desc = "Marcar calentamiento" if working else "Quitar calentamiento"
        nodes.extend(
            [
                '<node text="Press de Banca (Barra)" bounds="[48,450][1032,520]" />',
                f'<node text="{position}" bounds="[240,540][640,610]" />',
                f'<node text="Calent." content-desc="{warm_desc}" clickable="true" bounds="[700,540][800,620]" />',
                f'<node class="android.widget.EditText" text="{current["kg"]}" editable="true" bounds="[48,700][520,840]" />',
                f'<node class="android.widget.EditText" text="{current["reps"]}" editable="true" bounds="[560,700][1032,840]" />',
                '<node text="Fallo" clickable="true" bounds="[48,900][300,980]" />',
                f'<node text="RM auto {self.workout_best_e1rm:.0f}" clickable="true" bounds="[320,900][700,980]" />',
                '<node text="+ Serie" clickable="true" bounds="[720,900][900,980]" />',
                '<node text="Quitar" clickable="true" bounds="[920,900][1032,980]" />',
            ]
        )
        for idx, chip in enumerate(("0", "1", "2", "3", "4+", "—")):
            x1 = 48 + idx * 160
            nodes.append(
                f'<node text="" content-desc="RIR {chip}" clickable="true" bounds="[{x1},1040][{x1 + 140},1120]" />'
            )
        nodes.extend(
            [
                '<node content-desc="Completar y agregar serie" clickable="true" bounds="[700,1240][860,1330]" />',
                '<node content-desc="Completar serie" clickable="true" bounds="[880,1240][1032,1330]" />',
                '<node content-desc="Serie anterior" clickable="true" bounds="[48,1900][300,1980]" />',
                '<node content-desc="Serie siguiente" clickable="true" bounds="[780,1900][1032,1980]" />',
                "</node>",
            ]
        )
        return _xml_wrap("".join(nodes))

    def _set_screen(self, name: str) -> None:
        self.screen = name
        self.visited_screens.append(name)

    def dump_hierarchy(self, retries: int = 4) -> UiHierarchy:
        xml_text = self._render_workout_xml() if self.screen == "workout" else _MOCK_SCREENS[self.screen]
        self.last_xml = xml_text
        return UiHierarchy.from_xml(xml_text)

    def swipe_vertical(self, down: bool = True) -> None:
        self.actions.append("swipe")

    def _complete_current(self) -> None:
        current = self.workout_sets[self.workout_set_idx]
        current["done"] = True
        kg = float(str(current["kg"]) or 0)
        reps = int(str(current["reps"]) or 0)
        if current["set_type"] == "Serie" and kg > 0 and reps > 0:
            self.workout_vol_kg += int(kg * reps)
            e1rm = kg * (1.0 + reps / 30.0)
            if self.workout_completed_working > 0 and (
                kg > self.workout_best_kg or e1rm > self.workout_best_e1rm
            ):
                self.workout_pr = True
            self.workout_best_kg = max(self.workout_best_kg, kg)
            self.workout_best_e1rm = max(self.workout_best_e1rm, e1rm)
            self.workout_completed_working += 1
            self.workout_resting = True

    def _skip_rest(self) -> None:
        self.workout_resting = False
        for idx in range(self.workout_set_idx + 1, len(self.workout_sets)):
            if not self.workout_sets[idx]["done"]:
                self.workout_set_idx = idx
                break

    def tap_node(self, hierarchy: UiHierarchy, node: UiNode) -> None:
        tx, ty = hierarchy.resolve_tap_target(node)
        label = normalize_text(node.text or node.content_desc)
        self.actions.append(f"tap:{label}@({tx},{ty})")
        if self.screen == "onboarding" and re.search(SELECTORS["onboarding_continue"], label):
            self._set_screen("home")
        elif self.screen == "home":
            if re.search(SELECTORS["top_exercises_btn"], label):
                self.stack.append("home")
                self._set_screen("exercises")
            elif re.search(SELECTORS["card_routine_builder"], label):
                self.stack.append("home")
                self._set_screen("builder_initial")
            elif re.search(SELECTORS["hero_start_cta"], label):
                self.stack.append("home")
                self._set_screen("workout")
            elif re.search(SELECTORS["card_settings"], label):
                self.stack.append("home")
                self._set_screen("settings")
            elif re.search(SELECTORS["card_routine_groups"], label):
                self.stack.append("home")
                self._set_screen("groups")
            elif re.search(SELECTORS["card_history"], label):
                self.stack.append("home")
                self._set_screen("history")
            elif re.search(SELECTORS["card_goals"], label):
                self.stack.append("home")
                self._set_screen("goals")
        elif self.screen == "settings":
            if re.search(SELECTORS["debug_advance_day"], label):
                self.debug_offset_days += 1
            elif re.search(SELECTORS["debug_reset_clock"], label):
                self.debug_offset_days = 0
        elif self.screen in ("exercises", "exercises_filtered_banca"):
            if re.search(SELECTORS["bench_press"], label):
                self.stack.append("exercises")
                self._set_screen("exercise_detail")
        elif self.screen == "exercise_detail" and re.search(SELECTORS["close_btn"], label):
            self._set_screen(self.stack.pop() if self.stack else "exercises")
        elif self.screen == "builder_initial":
            if re.search(SELECTORS["move_up_btn"], label):
                self._set_screen("builder_reordered")
            elif re.search(SELECTORS["save_btn"], label):
                self._set_screen("home")
        elif self.screen == "builder_reordered" and re.search(SELECTORS["save_btn"], label):
            self._set_screen("home")
        elif self.screen in ("workout", "workout_swapped"):
            if self.screen == "workout" and self.workout_resting:
                if re.search(SELECTORS["skip_rest_btn"], label):
                    self._skip_rest()
                return
            current = self.workout_sets[self.workout_set_idx]
            if self.screen == "workout" and re.search(SELECTORS["set_type_warmup"], label):
                next_type = "Serie" if current["set_type"] != "Serie" else "Calentamiento"
                current["set_type"] = next_type
                self.visited_set_types.append(next_type)
            elif self.screen == "workout" and re.search(SELECTORS["rir_chips"], label):
                match = re.search(r"rir\s*([0-4])", label)
                if match:
                    current["rir"] = match.group(1)
            elif self.screen == "workout" and re.search(SELECTORS["add_set_btn"], label):
                self.workout_sets.append(self._blank_set())
            elif self.screen == "workout" and re.search(SELECTORS["failure_toggle"], label):
                current["fallo"] = True
            elif self.screen == "workout" and re.search(SELECTORS["complete_and_add_btn"], label):
                self._complete_current()
                self.workout_sets.append(self._blank_set())
            elif self.screen == "workout" and re.search(SELECTORS["complete_set_btn"], label):
                self._complete_current()
            elif re.search(SELECTORS["notes_btn"], label):
                self.stack.append(self.screen)
                self._set_screen("workout_notes")
            elif re.search(SELECTORS["alt_swap_btn"], label):
                self.stack.append(self.screen)
                self._set_screen("workout_alt")
            elif re.search(SELECTORS["finish_workout_btn"], label):
                self._set_screen("workout_summary")
        elif self.screen == "workout_notes" and re.search(SELECTORS["save_btn"], label):
            self._set_screen(self.stack.pop())
        elif self.screen == "workout_alt" and re.search(SELECTORS["alt_incline_press"], label):
            self.stack.pop()
            self._set_screen("workout_swapped")
        elif self.screen == "workout_summary" and re.search(SELECTORS["close_btn"], label):
            self._set_screen("home")

    def enter_text(self, node: UiNode, text: str, *, clear_first: bool = True, dismiss_ime: bool = True) -> None:
        self.actions.append(f"input:{text}")
        if self.screen == "exercises" and text == "Banca":
            self._set_screen("exercises_filtered_banca")
        elif self.screen == "exercises_filtered_banca" and text == "":
            self._set_screen("exercises")
        elif self.screen == "workout":
            current = self.workout_sets[self.workout_set_idx]
            if node.x1 < 540:
                current["kg"] = text
            else:
                current["reps"] = text

    def press_back(self) -> None:
        self.actions.append("back")
        self._set_screen(self.stack.pop() if self.stack else "home")


def discover_cases(cases_dir: Path = CASES_DIR) -> list[tuple[str, Callable[[UiDriver], None]]]:
    """Descubre tools/e2e/cases/issue*.py y expone su flow_issueNN(driver). No falla si no hay casos."""
    if not cases_dir.is_dir():
        return []
    cases: list[tuple[str, Callable[[UiDriver], None]]] = []
    for path in sorted(cases_dir.glob("issue*.py")):
        stem = path.stem
        func_name = f"flow_{stem}"
        try:
            spec = importlib.util.spec_from_file_location(f"gym_e2e_case_{stem}", path)
            if spec is None or spec.loader is None:
                continue
            module = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(module)
            fn = getattr(module, func_name, None)
            if not callable(fn):
                raise RuntimeError(f"{path} no expone {func_name}(driver)")
            cases.append((stem, fn))
        except Exception as exc:
            # Un caso que no carga es un fallo del gate, no un motivo para saltearlo:
            # saltearlo reportaria PASS sin haber verificado nada.
            raise RuntimeError(f"No se pudo cargar el caso {stem}: {exc}") from exc
    return cases


def run_self_tests() -> int:
    # 1. Negative & positive bottom NavigationBar checks (including tall NavigationBar y1 < 0.85*H)
    bad_h = UiHierarchy.from_xml(_MOCK_SCREENS["home_illegal_nav"])
    try:
        assert_no_bottom_navigation_bar(bad_h)
        raise AssertionError("Expected assert_no_bottom_navigation_bar to fail on home_illegal_nav")
    except AssertionError as exc:
        assert "NavigationBar" in str(exc)

    tall_nav_h = UiHierarchy.from_xml(
        _xml_wrap(
            '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
            '<node class="androidx.compose.material3.NavigationBar" bounds="[0,2000][1080,2400]">'
            '  <node text="Hoy" clickable="true" bounds="[40,2100][340,2350]" />'
            '  <node text="Rutinas" clickable="true" bounds="[370,2100][700,2350]" />'
            '  <node text="Ajustes" clickable="true" bounds="[730,2100][1040,2350]" />'
            "</node></node>"
        )
    )
    try:
        assert_no_bottom_navigation_bar(tall_nav_h)
        raise AssertionError("Expected assert_no_bottom_navigation_bar to fail on tall NavigationBar")
    except AssertionError as exc:
        assert "NavigationBar" in str(exc)

    safe_cta_h = UiHierarchy.from_xml(
        _xml_wrap(
            '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
            '<node class="android.widget.Button" text="Guardar" clickable="true" bounds="[60,2120][1020,2240]" />'
            "</node>"
        )
    )
    assert_no_bottom_navigation_bar(safe_cta_h)

    # 2. Negative tests: AdbClient clean-exit guard (exit 2), including offline/missing --target never falling back
    client = AdbClient.__new__(AdbClient)
    for bad_devices, target, expected_word in (
        ([], None, "No hay ningún dispositivo ADB conectado"),
        ([("ZY22ABC", "unauthorized", "model:motorola")], None, "NO autorizado"),
        ([("D1", "device", ""), ("D2", "device", "")], None, "Múltiples dispositivos"),
        ([("emulator-5554", "device", ""), ("192.168.1.98:44053", "offline", "")], "192.168.1.98:44053", "192.168.1.98:44053"),
        ([("emulator-5554", "device", "")], "192.168.1.98:44053", "192.168.1.98:44053"),
    ):
        try:
            client.select_device_from_list(bad_devices, target=target)
            raise AssertionError(f"Expected DeviceGuardError for {bad_devices} target={target}")
        except DeviceGuardError as exc:
            assert exc.exit_code == 2 and expected_word in str(exc), str(exc)

    # 2b. ensure_device skips `adb connect` for USB/mDNS serials and runs it for host:port
    class _FakeTargetClient(AdbClient):
        def __init__(self) -> None:
            self.adb_bin = "adb"
            self.serial = None
            self.calls: list[list[str]] = []

        def _run(self, args: list[str], *, check: bool = True, binary: bool = False) -> subprocess.CompletedProcess:
            self.calls.append(args)
            if args == ["devices", "-l"]:
                out = (
                    "List of devices attached\n"
                    "ZA2237TDMM device product:motorola\n"
                    "adb-ZA2237TDMM-aQXk4C._adb-tls-connect._tcp device product:motorola\n"
                    "192.168.1.98:44053 device product:motorola\n"
                )
                return subprocess.CompletedProcess(args, 0, out, "")
            return subprocess.CompletedProcess(args, 0, f"connected to {args[1]}", "")

    for tgt, expects_connect in (
        ("ZA2237TDMM", False),
        ("adb-ZA2237TDMM-aQXk4C._adb-tls-connect._tcp", False),
        ("192.168.1.98:44053", True),
    ):
        fc = _FakeTargetClient()
        assert fc.ensure_device(tgt, None) == tgt
        has_connect = any(c[:1] == ["connect"] for c in fc.calls)
        assert has_connect == expects_connect, (tgt, fc.calls)

    # 3. UTF-8 subprocess decoding under Windows cp1252 (PYTHONUTF8=0)
    py_client = AdbClient(adb_bin=sys.executable)
    utf8_sample = "Tríceps · Aproximación · Dormí mal — OK"
    proc = py_client._run(
        ["-c", f"import sys; sys.stdout.buffer.write({utf8_sample.encode('utf-8')!r})"]
    )
    assert proc.stdout == utf8_sample, f"UTF-8 decode mismatch: {proc.stdout!r}"

    # 4. Clickable-ancestor + inputs de la card única (2 editables reales, sin filas ni RIR editable)
    onb_h = UiHierarchy.from_xml(_MOCK_SCREENS["onboarding"])
    es_text_node = onb_h.find_nodes(SELECTORS["lang_es"])[-1]
    assert not es_text_node.clickable
    assert onb_h.resolve_tap_target(es_text_node) == (280, 400)

    card_h = UiHierarchy.from_xml(
        _xml_wrap(
            '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
            '<node bounds="[40,300][1040,900]">'
            '  <node text="Serie 1 de 3" bounds="[240,340][640,410]" />'
            '  <node class="android.widget.EditText" text="80" editable="true" bounds="[48,520][520,660]" />'
            '  <node class="android.widget.EditText" text="5" editable="true" bounds="[560,520][1032,660]" />'
            '  <node content-desc="Completar serie" clickable="true" bounds="[880,700][1032,790]" />'
            "</node>"
            '<node class="android.widget.EditText" text="Nota" editable="true" bounds="[40,1600][1040,1800]" />'
            "</node>"
        )
    )
    card_done = card_h.find_nodes(SELECTORS["complete_set_btn"])
    assert len(card_done) == 1
    card_inputs = card_h.find_card_inputs(card_done[0])
    assert [n.text for n in card_inputs] == ["80", "5"], [n.text for n in card_inputs]
    assert all(n.text != "Nota" for n in card_inputs)

    # 4b. Selectores reales: toggle binario, botón check+plus y "+ Serie"
    warm_pill = UiHierarchy.from_xml(
        _xml_wrap(
            '<node class="android.widget.FrameLayout" bounds="[0,0][1080,2400]">'
            '<node text="Calent." content-desc="Marcar calentamiento" clickable="true" bounds="[700,540][800,620]" />'
            '<node content-desc="Completar serie" clickable="true" bounds="[880,1240][1032,1330]" />'
            '<node content-desc="Completar y agregar serie" clickable="true" bounds="[700,1240][860,1330]" />'
            '<node text="+ Serie" clickable="true" bounds="[720,900][900,980]" />'
            "</node>"
        )
    )
    assert len(warm_pill.find_nodes(SELECTORS["set_type_warmup_on"])) == 1
    assert len(warm_pill.find_nodes(SELECTORS["set_type_warmup_off"])) == 0
    assert len(warm_pill.find_nodes(SELECTORS["complete_set_btn"])) == 1
    assert len(warm_pill.find_nodes(SELECTORS["complete_and_add_btn"])) == 1
    assert len(warm_pill.find_nodes(SELECTORS["add_set_btn"])) == 1

    # 4c. Carga dinámica de casos tools/e2e/cases/issue*.py
    with tempfile.TemporaryDirectory(prefix="gym_e2e_cases_") as tmp_cases:
        cases_dir = Path(tmp_cases)
        (cases_dir / "issue99.py").write_text(
            "def flow_issue99(driver):\n    driver.actions.append('case99')\n", encoding="utf-8"
        )
        (cases_dir / "ignored_case.py").write_text("raise RuntimeError('must not load')\n", encoding="utf-8")
        discovered = discover_cases(cases_dir)
        assert [name for name, _ in discovered] == ["issue99"], discovered
        probe = _MockUiDriver(Path(tmp_cases))
        discovered[0][1](probe)
        assert "case99" in probe.actions
        # Un issue*.py que no carga es fallo del gate, no un skip silencioso.
        (cases_dir / "issue98.py").write_text("raise RuntimeError('broken case')\n", encoding="utf-8")
        try:
            discover_cases(cases_dir)
            raise AssertionError("discover_cases debió fallar con un issue98.py roto")
        except RuntimeError:
            pass
    discover_cases(Path(__file__).resolve().parent / "cases")  # no debe fallar si está vacío

    # 5. Run all 6 E2E flows end-to-end against offline mock driver (card única)
    with tempfile.TemporaryDirectory(prefix="gym_adb_selftest_") as tmp:
        driver = _MockUiDriver(Path(tmp))
        runner = E2EFlowRunner(driver)
        runner.flow_onboarding()
        runner.flow_main_panel()
        assert "settings" in driver.visited_screens, driver.visited_screens
        runner.flow_exercises_compendium()
        runner.flow_guided_routine_builder()
        runner.flow_active_workout()
        assert driver.visited_set_types == ["Serie", "Calentamiento", "Serie"], driver.visited_set_types
        assert driver.workout_vol_kg > 800 and driver.workout_pr, (driver.workout_vol_kg, driver.workout_pr)
        assert driver.workout_sets[1]["fallo"] is True, driver.workout_sets
        runner.flow_adaptive_scheduling_charts_goals()
        assert driver.debug_offset_days == 0, f"Debug clock offset not reset: {driver.debug_offset_days}"
        assert len(driver.actions) >= 25, driver.actions
        assert any(a.startswith("tap:saltar descanso") for a in driver.actions), driver.actions

    # 6. El mock de la card única expone exactamente 2 EditText (kg y reps), sin RIR/RM editables
    with tempfile.TemporaryDirectory(prefix="gym_adb_card_") as tmp:
        driver_card = _MockUiDriver(Path(tmp))
        driver_card.screen = "workout"
        card_xml = driver_card._render_workout_xml()
        card_tree = UiHierarchy.from_xml(card_xml)
        editables = [n for n in card_tree.all_nodes if n.editable]
        assert len(editables) == 2, [n.text for n in editables]
        assert len(card_tree.find_nodes(SELECTORS["rir_chips"])) >= 4

    print("[SELF-TEST PASS] Verified XML parser, bounds, clickable-ancestor, single-card inputs (kg/reps), binary warmup toggle, real selectors (Completar serie/check+plus/+ Serie/RIR chips), dynamic case discovery, UTF-8 decoding, tall NavigationBar, device guard (exit 2), rest-skip and all 6 E2E flows.")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="ADB UI-Automator E2E verification for gym-app.")
    parser.add_argument("--target", help="Wireless/USB ADB target (e.g. 192.168.1.98:44053)")
    parser.add_argument("--pair", nargs=2, metavar=("HOST:PORT", "CODE"), help="Wireless pairing host:port and 6-digit code")
    parser.add_argument(
        "--apk",
        type=Path,
        default=Path("app/build/outputs/apk/prod/debug/app-prod-debug.apk"),
        help="Path to debug APK",
    )
    parser.add_argument("--skip-install", action="store_true", help="Launch existing installed com.gymapp without installing APK")
    parser.add_argument("--fresh", action="store_true", help="Run `pm clear com.gymapp` before starting")
    parser.add_argument(
        "--flow",
        choices=("none", "all", "onboarding", "panel", "exercises", "builder", "workout", "adaptive"),
        default="all",
        help="Flow subset to run",
    )
    parser.add_argument("--artifacts-dir", type=Path, default=Path("tools/e2e/artifacts"), help="Failure dump directory")
    parser.add_argument("--disable-animations", action="store_true", help="Temporarily set animator_duration_scale 0")
    parser.add_argument("--fast-dump", action="store_true", help="Leer con DumpServerTest AndroidX (una conexion, muchas lecturas)")
    parser.add_argument(
        "--fast-apk",
        type=Path,
        default=Path("app/build/outputs/apk/androidTest/prod/debug/app-prod-debug-androidTest.apk"),
        help="APK androidTest del DumpServer",
    )
    parser.add_argument("--fast-port", type=int, default=7878, help="Puerto host para el DumpServer")
    parser.add_argument("--cases", action="store_true", help="Run discovered tools/e2e/cases/issue*.py flows after base flows")
    parser.add_argument(
        "--shard",
        metavar="INDEX/TOTAL",
        help="Run only cases with index % TOTAL == INDEX (0-based, sorted by filename), e.g. 1/3.",
    )
    parser.add_argument(
        "--case",
        action="append",
        metavar="NAME",
        help="Run only this case (repeatable), e.g. --case issue_35_card. Implica --cases.",
    )
    parser.add_argument("--dry-run", "--self-test", dest="self_test", action="store_true", help="Run offline mock XML self-tests")
    args = parser.parse_args()

    if args.self_test:
        return run_self_tests()

    prev_anim_scale: str | None = None
    adb: AdbClient | None = None
    driver: UiDriver | None = None
    fast_dumper: FastDumper | None = None
    current_step = "init"
    try:
        adb = AdbClient()
        serial = adb.ensure_device(args.target, tuple(args.pair) if args.pair else None)
        print(f"[ADB] Connected device: {serial}")

        if args.disable_animations:
            prev = adb._run(["shell", "settings", "get", "global", "animator_duration_scale"], check=False)
            prev_anim_scale = prev.stdout.strip() or "1.0"
            adb._run(["shell", "settings", "put", "global", "animator_duration_scale", "0"])

        adb.install_and_launch(args.apk, skip_install=args.skip_install, fresh=args.fresh)
        driver = UiDriver(adb, args.artifacts_dir)
        if args.fast_dump:
            fast_dumper = FastDumper(adb, args.fast_apk, args.fast_port)
            fast_dumper.start()
            driver.fast_dumper = fast_dumper
        runner = E2EFlowRunner(driver)

        # Con --fresh install_and_launch() deja la app en el onboarding (selector de idioma).
        # Los flows asumen Home: sin este reset, --flow workout (lo que corre el gate) hace
        # Back 8 veces y muere en wait_for(hero_today_routine). Se exceptúa "onboarding"
        # para no perder esa cobertura cuando se pide explícitamente.
        if args.fresh and args.flow != "onboarding":
            reset_app(driver)

        flow_map: list[tuple[str, Callable[[], None]]] = [
            ("onboarding", runner.flow_onboarding),
            ("panel", runner.flow_main_panel),
            ("exercises", runner.flow_exercises_compendium),
            ("builder", runner.flow_guided_routine_builder),
            ("workout", runner.flow_active_workout),
            ("adaptive", runner.flow_adaptive_scheduling_charts_goals),
        ]
        for name, fn in flow_map:
            if args.flow in ("all", name):
                current_step = name
                print(f"[FLOW] Running {name}...")
                dumps_before = driver.dump_count
                fn()
                flow_dumps = driver.dump_count - dumps_before
                flow_cap = MAX_FLOW_DUMPS.get(name)
                if flow_cap is not None and flow_dumps > flow_cap:
                    raise AssertionError(
                        f"Flow {name}: {flow_dumps} dumps > tope {flow_cap} (regresion de lecturas)"
                    )
                print(f"[PASS] Flow {name} ({flow_dumps} dumps)")

        if args.cases or args.case:
            cases = discover_cases()
            if args.shard:
                try:
                    shard_index, shard_total = (int(part) for part in args.shard.split("/"))
                except ValueError as exc:
                    raise RuntimeError(f"--shard invalido {args.shard!r}; usa INDEX/TOTAL") from exc
                if shard_total <= 0 or not 0 <= shard_index < shard_total:
                    raise RuntimeError(f"--shard fuera de rango: {args.shard!r}")
                cases = [
                    (name, fn) for index, (name, fn) in enumerate(cases) if index % shard_total == shard_index
                ]
                print(f"[SHARD] {shard_index}/{shard_total}: {[name for name, _ in cases]}")
            if args.case:
                missing = sorted(set(args.case) - {name for name, _ in cases})
                if missing:
                    raise RuntimeError(f"Casos no encontrados: {missing}; disponibles: {[n for n, _ in cases]}")
                cases = [(name, fn) for name, fn in cases if name in set(args.case)]
            if not cases:
                print("[CASES] No issueNN.py cases found; nothing to run.")
            for case_name, case_fn in cases:
                current_step = f"case:{case_name}"
                print(f"[CASE] Running {case_name}...")
                dumps_before = driver.dump_count
                case_fn(driver)
                case_dumps = driver.dump_count - dumps_before
                case_cap = MAX_CASE_DUMPS.get(case_name, DEFAULT_CASE_DUMPS_CAP)
                if case_dumps > case_cap:
                    raise AssertionError(
                        f"Case {case_name}: {case_dumps} dumps > tope {case_cap} (regresion de lecturas)"
                    )
                print(f"[PASS] Case {case_name} ({case_dumps} dumps)")

        adb.check_logcat_crashes()
        print(f"[E2E] uiautomator dumps: {driver.dump_count} (cada uno ~2 s)")
        if fast_dumper is not None:
            fast_avg = fast_dumper.total_ms / max(1, fast_dumper.count)
            print(
                f"[E2E] fast dumps: {fast_dumper.count} lecturas, {fast_dumper.total_ms} ms de dump, "
                f"avg {fast_avg:.0f} ms"
            )
        print("[E2E PASS] All requested ADB UI-Automator flows passed with zero crashes.")
        return 0
    except DeviceGuardError as exc:
        print(f"[ADB DEVICE REQUIRED] {exc}", file=sys.stderr)
        return exc.exit_code
    except Exception as exc:
        if driver is not None:
            driver.capture_failure(current_step)
        print(f"[E2E FAIL] Step '{current_step}' failed: {exc}", file=sys.stderr)
        return 1
    finally:
        if fast_dumper is not None:
            try:
                fast_dumper.stop()
            except Exception:
                pass
        if adb is not None and prev_anim_scale is not None:
            try:
                adb._run(["shell", "settings", "put", "global", "animator_duration_scale", prev_anim_scale], check=False)
            except Exception:
                pass


if __name__ == "__main__":
    sys.exit(main())
