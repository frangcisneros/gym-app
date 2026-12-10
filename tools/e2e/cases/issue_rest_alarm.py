"""E2E del aviso de fin de descanso con pantalla bloqueada (P0 Motorola edge 60 pro).

Camino verificado: al programar el descanso, GymViewModel agenda una alarma
(RestFinishedAlarm) -> RestFinishedReceiver -> notificación en el canal
"rest_finished_v1" (IMPORTANCE_HIGH con sonido corto). El caso apaga la pantalla,
espera el fin y comprueba:

* existe una notificación en el canal rest_finished_v1,
* el canal tiene sonido (mSound no nulo),
* el dispositivo estaba Asleep con la pantalla apagada,
* no queda la alarma pendiente de RestFinishedReceiver.

Cubre las dos ramas del permiso SCHEDULE_EXACT_ALARM forzando el appop desde el caso:

* rama A (appops allow): alarma exacta, aviso con tolerancia de remaining+45 s.
* rama B (appops ignore): fallback setAndAllowWhileIdle, aviso con tolerancia
  generosa de remaining+120 s y sin alarma pendiente al final.

El appop se restaura al valor original al terminar (regla del harness).
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import SELECTORS, reset_app

REST_START = r"iniciar\s+descanso|start\s+rest"
MINUS_15 = r"^-\s*15\s*s$"
REMAINING = r"^\d{1,2}:\d{2}$"
CHANNEL_ID = "rest_finished_v1"
EXACT_ALARM_OP = "SCHEDULE_EXACT_ALARM"
TARGET_REMAINING_S = 25


def _ensure_active_workout(driver) -> None:
    hierarchy = driver.dump_hierarchy()
    if hierarchy.find_nodes(SELECTORS["complete_set_btn"]) or hierarchy.find_nodes(SELECTORS["skip_rest_btn"]):
        if hierarchy.find_nodes(SELECTORS["skip_rest_btn"]):
            driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
        return
    driver.tap_text(SELECTORS["hero_start_cta"])
    if driver.dump_hierarchy().find_nodes(r"omitir|skip"):
        driver.tap_text(r"omitir|skip", scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)


def _remaining_seconds(driver) -> int | None:
    hierarchy = driver.dump_hierarchy()
    for node in hierarchy.all_nodes:
        text = (node.text or "").strip()
        if re.match(REMAINING, text):
            minutes, seconds = text.split(":")
            return int(minutes) * 60 + int(seconds)
    return None


def _pending_alarm_lines(driver) -> list[str]:
    out = driver.adb._run(["shell", "dumpsys", "alarm"], check=False).stdout or ""
    lines = out.splitlines()
    start = next((i for i, line in enumerate(lines) if "pending alarms:" in line), None)
    if start is None:
        return []
    # La lista pendiente termina antes de LazyAlarmStore/Removal history; el historial
    # incluye snapshots de alarmas ya canceladas con el mismo tag.
    block = []
    for line in lines[start + 1:]:
        if re.match(r"^\S|^  (LazyAlarmStore stats|Pending user blocked background alarms|Scheduled user wakeups|App Alarm history|Temporary Quota Reserves|Allow while idle|Removal history|Top Alarms|Alarm Stats|Alarm manager stats)", line):
            break
        block.append(line)
    return [line.strip() for line in block if "RestFinishedReceiver" in line]


def _appops_mode(driver) -> str:
    """Modo actual del appop SCHEDULE_EXACT_ALARM (allow/ignore/default)."""
    for form in (
        ["shell", "appops", "get", "com.gymapp", EXACT_ALARM_OP],
        ["shell", "cmd", "appops", "get", "com.gymapp", EXACT_ALARM_OP],
    ):
        proc = driver.adb._run(form, check=False)
        out = proc.stdout or ""
        for line in out.splitlines():
            if line.startswith(EXACT_ALARM_OP + ":"):
                return line.split(":", 1)[1].strip()
    return "default"


def _set_appops(driver, mode: str) -> None:
    """Fija el appop probando `appops set` y, si el AVD no lo tiene, `cmd appops set`."""
    attempts = (
        ["shell", "appops", "set", "com.gymapp", EXACT_ALARM_OP, mode],
        ["shell", "cmd", "appops", "set", "com.gymapp", EXACT_ALARM_OP, mode],
    )
    for form in attempts:
        proc = driver.adb._run(form, check=False)
        combined = ((proc.stdout or "") + (proc.stderr or "")).strip()
        if proc.returncode == 0 and "Unknown" not in combined and "Error" not in combined:
            return
    raise AssertionError(f"No se pudo fijar el appop {EXACT_ALARM_OP}={mode}")


def _wakefulness(driver) -> str:
    out = driver.adb._run(["shell", "dumpsys", "power"], check=False).stdout or ""
    for line in out.splitlines():
        if "mWakefulness=" in line:
            return line.split("mWakefulness=")[1].strip()
    return "unknown"


def _channel_line(driver) -> str:
    out = driver.adb._run(["shell", "dumpsys", "notification", "--noredact"], check=False).stdout or ""
    for line in out.splitlines():
        if "mId='" + CHANNEL_ID + "'" in line:
            return line
    return ""


def _reset_to_home(driver) -> None:
    """Estado limpio: pm clear + onboarding + pantalla de telemetría (regla del harness)."""
    reset_app(driver)
    # El onboarding 0.3.8 agrega la pantalla de telemetría justo después del idioma.
    for _ in range(3):
        hierarchy = driver.dump_hierarchy()
        accept = hierarchy.find_nodes(r"^aceptar$|^accept$")
        if not accept:
            break
        driver.tap_node(hierarchy, accept[0])
        time.sleep(1.0)
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=20.0)


def _rest_flow(driver, appops_mode: str, tolerance_extra: int, label: str) -> None:
    """Programa un descanso corto, apaga la pantalla y verifica el aviso al terminar."""
    _reset_to_home(driver)
    # pm clear puede devolver el appop a default: se fija después del reset.
    _set_appops(driver, appops_mode)
    print(f"[E2E] {label}: appops {EXACT_ALARM_OP}={_appops_mode(driver)}")
    _ensure_active_workout(driver)

    hierarchy = driver.dump_hierarchy()
    start = hierarchy.find_nodes(REST_START, match_attr="content-desc") or hierarchy.find_nodes(REST_START)
    assert start, "No se encontró el icono Iniciar descanso en la card de la serie"
    driver.tap_node(hierarchy, start[0])
    driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=10.0)

    # Bajar el descanso a ~25s para que el caso no espere el minuto y medio completo.
    for _ in range(12):
        rem = _remaining_seconds(driver)
        if rem is not None and rem <= TARGET_REMAINING_S:
            break
        hierarchy = driver.dump_hierarchy()
        minus = hierarchy.find_nodes(MINUS_15)
        assert minus, "No se encontró el botón -15 s del descanso"
        driver.tap_node(hierarchy, minus[0])
        time.sleep(0.7)
    remaining = _remaining_seconds(driver)
    assert remaining is not None, "No se pudo leer el tiempo restante del descanso"

    pending = _pending_alarm_lines(driver)
    assert pending, (
        "Issue P0: no hay alarma pendiente de RestFinishedReceiver tras programar el descanso"
    )
    print(f"[E2E] {label}: alarma pendiente -> {pending[0]}")
    print(f"[E2E] {label}: detalle -> " + " | ".join(_pending_alarm_detail(driver)))

    # Pantalla apagada: el proceso queda en background/doze.
    driver.adb._run(["shell", "input", "keyevent", "26"], check=False)
    time.sleep(3.0)
    wakefulness = _wakefulness(driver)
    assert "Asleep" in wakefulness, (
        f"Issue P0: la pantalla debería quedar apagada (Asleep), dumpsys power dice {wakefulness}"
    )

    deadline = time.time() + remaining + tolerance_extra
    notified = False
    while time.time() < deadline:
        out = driver.adb._run(["shell", "dumpsys", "notification", "--noredact"], check=False).stdout or ""
        if "channel=" + CHANNEL_ID in out:
            notified = True
            break
        time.sleep(2.0)
    assert notified, (
        f"Issue P0: no apareció la notificación del canal {CHANNEL_ID} al terminar el descanso "
        "con la pantalla bloqueada"
    )

    # Evidencia visual del lockscreen (despertar sin desbloquear) mientras la notificación vive.
    driver.adb._run(["shell", "input", "keyevent", "82"], check=False)
    time.sleep(0.6)
    driver.adb._run(["shell", "cmd", "statusbar", "expand-notifications"], check=False)
    time.sleep(1.0)
    png = driver.adb._run(["exec-out", "screencap", "-p"], check=False, binary=True)
    if png.returncode == 0 and png.stdout:
        driver.artifacts_dir.mkdir(parents=True, exist_ok=True)
        (driver.artifacts_dir / "issue_rest_alarm_lockscreen.png").write_bytes(png.stdout)
    driver.adb._run(["shell", "input", "keyevent", "26"], check=False)

    channel = _channel_line(driver)
    assert channel, f"Issue P0: falta el canal {CHANNEL_ID} en dumpsys notification"
    assert "mSound=null" not in channel, (
        f"Issue P0: el canal {CHANNEL_ID} no tiene sonido: {channel}"
    )

    assert not _pending_alarm_lines(driver), (
        "Issue P0: la alarma de RestFinishedReceiver quedó pendiente después del aviso"
    )
    print(f"[E2E] {label}: aviso OK y sin alarma pendiente")


def _pending_alarm_detail(driver) -> list[str]:
    """Líneas del bloque pendiente de RestFinishedReceiver (tipo y ventana como evidencia)."""
    out = driver.adb._run(["shell", "dumpsys", "alarm"], check=False).stdout or ""
    lines = out.splitlines()
    start = next((i for i, line in enumerate(lines) if "pending alarms:" in line), None)
    if start is None:
        return []
    block = []
    for line in lines[start + 1:]:
        if re.match(r"^\S|^  (LazyAlarmStore stats|Pending user blocked background alarms|Scheduled user wakeups|App Alarm history|Temporary Quota Reserves|Allow while idle|Removal history|Top Alarms|Alarm Stats|Alarm manager stats)", line):
            break
        block.append(line)
    detail = []
    for i, line in enumerate(block):
        if "RestFinishedReceiver" in line:
            detail.extend(l.strip() for l in block[i:i + 5])
    return detail


def flow_issue_rest_alarm(driver) -> None:
    """Rama A (exacta) y rama B (fallback) del aviso de fin de descanso."""
    original = _appops_mode(driver)
    print(f"[E2E] appops original {EXACT_ALARM_OP}={original}")
    try:
        _set_appops(driver, "allow")
        _rest_flow(driver, "allow", tolerance_extra=45, label="rama A exacta")
        _set_appops(driver, "ignore")
        _rest_flow(driver, "ignore", tolerance_extra=120, label="rama B fallback")
    finally:
        # Si el caso falla con la pantalla apagada, el próximo reset tiene que poder despertarla.
        driver.adb._run(["shell", "input", "keyevent", "224"], check=False)  # KEYCODE_WAKEUP
        driver.adb._run(["shell", "wm", "dismiss-keyguard"], check=False)
        restore = original if original in ("allow", "ignore", "default") else "default"
        _set_appops(driver, restore)
        print(f"[E2E] appops restaurado a {restore} (leído={_appops_mode(driver)})")
