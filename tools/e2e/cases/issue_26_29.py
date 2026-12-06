"""E2E para issues #26 y #29.

#26: la card de la serie actual debe entrar completa sin scroll vertical.
#29: al enfocar peso/reps el campo queda arriba del teclado, con un scrim suave,
     y RIR/Quitar siguen visibles y tapeables.

El harness ADB no expone el borde del IME como propiedad de `UiDriver`. Este caso
lo resuelve con `adb shell dumpsys window` (mImeSourceFrame) y, si el OEM no lo
publica, cae a un limite conservador del 60% de la pantalla. Si ningun camino
devuelve datos, el fallo lo dice explicitamente.
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import SELECTORS, reset_app

CARD_ALT_ANCHOR = r"alternativa|alternative"
CARD_REMOVE = r"^quitar$|^remove$"
SCRIM = r"fondo atenuado|dimmed background"
PRE_WORKOUT_SKIP = r"omitir|skip"
# El contenedor vertical scrolleable de la card medía toda el area de contenido.
# Un LazyRow horizontal (variantes) es legitimo y mide ~32 dp; se excluye por alto.
VERTICAL_SCROLL_MIN_PX = 120


def _ensure_active_workout(driver) -> None:
    """Abre una sesion activa si el caso corre sin el flow base."""
    hierarchy = driver.dump_hierarchy()
    # "volumen|kg|series" tambien aparece en HOME: la card real se detecta por el check.
    if hierarchy.find_nodes(SELECTORS["complete_set_btn"]) or hierarchy.find_nodes(SELECTORS["skip_rest_btn"]):
        if hierarchy.find_nodes(SELECTORS["skip_rest_btn"]):
            driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
        return
    driver.tap_text(SELECTORS["hero_start_cta"])
    if driver.dump_hierarchy().find_nodes(PRE_WORKOUT_SKIP):
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)


def _card_region(hierarchy):
    """Limites verticales de la card enfocada usando Alternativa y Quitar como anclas."""
    alt = hierarchy.find_nodes(CARD_ALT_ANCHOR, match_attr="content-desc")
    remove = hierarchy.find_nodes(CARD_REMOVE)
    assert alt, "No se encontro el boton Alternativa de la card de la serie actual"
    assert remove, "No se encontro el boton Quitar de la card de la serie actual"
    top = min(n.y1 for n in alt) - 8
    bottom = max(n.y2 for n in remove) + 8
    return top, bottom


def _assert_no_card_vertical_scroll(driver) -> None:
    hierarchy = driver.dump_hierarchy()
    top, bottom = _card_region(hierarchy)
    offenders = [
        n
        for n in hierarchy.all_nodes
        if n.scrollable and top <= n.cy <= bottom and n.height >= VERTICAL_SCROLL_MIN_PX
    ]
    assert not offenders, (
        "Issue #26: la card de la serie actual todavia tiene un contenedor scrollable "
        f"alto (>= {VERTICAL_SCROLL_MIN_PX}px): "
        + ", ".join(f"{n.clazz}{n.bounds}" for n in offenders)
    )


def _ime_top_px(driver, screen_h: int) -> int | None:
    """Borde superior del IME en px, o None si el dispositivo no lo publica.

    Fuentes, en orden:
    1. `dumpsys window displays` / `dumpsys window`: mImeSourceFrame=Rect(l,t - r,b).
    2. Lineas de insets con frame=... y la palabra ime.
    """
    rect_rx = re.compile(
        r"mImeSourceFrame=Rect\(\s*(-?\d+),\s*(-?\d+)\s*-\s*(-?\d+),\s*(-?\d+)\s*\)"
    )
    for args in (["shell", "dumpsys", "window", "displays"], ["shell", "dumpsys", "window"]):
        proc = driver.adb._run(args, check=False)
        out = proc.stdout or ""
        match = rect_rx.search(out)
        if match:
            top, bottom = int(match.group(2)), int(match.group(4))
            if 0 < top < bottom <= screen_h + 1:
                return top
    proc = driver.adb._run(["shell", "dumpsys", "window"], check=False)
    frame_rx = re.compile(r"frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")
    for line in (proc.stdout or "").splitlines():
        if "ime" not in line.lower():
            continue
        match = frame_rx.search(line)
        if not match:
            continue
        top, bottom = int(match.group(2)), int(match.group(4))
        if 0 < top < bottom <= screen_h + 1:
            return top
    return None


def _assert_field_above_ime(driver, hierarchy, field) -> None:
    ime_top = _ime_top_px(driver, hierarchy.screen_h)
    if ime_top is not None:
        assert field.y2 <= ime_top, (
            f"Issue #29: el campo enfocado llega hasta y={field.y2} y el IME empieza en "
            f"y={ime_top}; el bringIntoView no lo dejo completo arriba del teclado"
        )
        return
    # Fallback documentado: sin mImeSourceFrame, el teclado ocupa al menos el 40% inferior.
    limit = int(hierarchy.screen_h * 0.60)
    assert field.y2 <= limit, (
        "Issue #29: no se pudo leer el borde del IME en este dispositivo "
        f"(falta helper que exponga mImeSourceFrame); el campo termina en y={field.y2} "
        f"y el limite conservador es y={limit}"
    )


def flow_issue_26_29(driver) -> None:
    """Verifica card sin scroll, campo sobre el IME, scrim y RIR/Quitar tapeables."""
    _ensure_active_workout(driver)
    _assert_no_card_vertical_scroll(driver)

    hierarchy = driver.dump_hierarchy()
    complete = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
    assert complete, "Falta el boton Completar serie en la card activa"
    inputs = hierarchy.find_card_inputs(complete[0])
    assert len(inputs) >= 2, (
        f"Issue #29: se esperaban los campos de peso y reps en la card, hay {len(inputs)}"
    )

    # Enfocar peso sin cerrar el teclado (enter_text lo ocultaria).
    driver.tap_node(hierarchy, inputs[0])
    time.sleep(0.9)
    focused_hierarchy = driver.dump_hierarchy()

    editing = [n for n in focused_hierarchy.all_nodes if n.editable and n.focused]
    assert editing, "Issue #29: el campo de peso no tomo foco o no quedo visible con el teclado"
    field = editing[0]
    _assert_field_above_ime(driver, focused_hierarchy, field)

    assert focused_hierarchy.find_nodes(SCRIM), (
        "Issue #29: no aparece el scrim suave mientras el teclado esta abierto"
    )

    remove = focused_hierarchy.find_nodes(CARD_REMOVE)
    rir = focused_hierarchy.find_nodes(SELECTORS["rir_chips"])
    failure = focused_hierarchy.find_nodes(SELECTORS["failure_toggle"])
    assert remove, "Issue #26/#29: el boton Quitar no quedo visible en la card compacta"
    # Con "Detectar fallo automatico (RIR 0)" prendido, la app oculta los chips de RIR.
    assert rir or failure, (
        "Issue #26/#29: ni los chips de RIR ni la pill Fallo quedaron visibles en la card compacta"
    )

    ime_top = _ime_top_px(driver, focused_hierarchy.screen_h)
    visible_limit = ime_top or int(focused_hierarchy.screen_h * 0.60)
    for node in (remove[0], (rir or failure)[0]):
        target = node
        while target is not None and not target.clickable:
            target = target.parent
        assert target is not None, f"Nodo no tapeable: {node.text or node.content_desc}"
        assert 0 <= node.y1 and node.y2 <= visible_limit, (
            f"Issue #26: nodo fuera del area visible sobre el teclado: "
            f"{node.text or node.content_desc} {node.bounds}"
        )

    driver.press_back()
