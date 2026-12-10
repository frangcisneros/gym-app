"""E2E case para issue #27: reordenar ejercicios del carrusel con long-press drag.

Requiere una sesión activa con >= 2 ejercicios en el carrusel (la rutina del flow
base, "Push E2E", trae 3). Verifica:

1. El long-press drag mueve un ejercicio a otra posición (orden leído del dump).
2. El orden sobrevive un force-stop + relanzamiento de la app.
3. El gap entre cards del carrusel es compacto (medido por bounds).

Nota: el harness no expone force-stop como método del driver; el caso usa el
ADB del driver (`driver.adb._run(["shell", "am", "force-stop", ...])`) sin
tocar `adb_e2e_verify.py`.
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import MAIN_ACTIVITY, PACKAGE_ID, SELECTORS, reset_app

ADD_CARD = r"agregar\s+ejercicio|add\s+exercise"
PRE_START_SKIP = r"omitir|skip"
SKIP_WARMUPS = r"saltear|skip\s+warmups?"
SET_COUNT = re.compile(r"^\d+\s*/\s*\d+$")


def _cards(hierarchy):
    """Cards del carrusel con su nombre; ancla en '+ Agregar' o en la fila 'tiempo'."""
    add_nodes = hierarchy.find_nodes(ADD_CARD)
    if add_nodes:
        add = max(add_nodes, key=lambda n: n.cy)
        row_cy, row_h, min_w, max_w = add.cy, max(48, add.height), 0.5 * add.width, 3 * add.width
    else:
        time_nodes = [
            n
            for n in hierarchy.all_nodes
            if n.text and n.text.strip().lower().startswith(("tiempo", "time"))
        ]
        if time_nodes:
            anchor = max(time_nodes, key=lambda n: n.cy)
            cur = anchor
            while cur is not None and not cur.clickable:
                cur = cur.parent
            anchor = cur or anchor
            row_cy, row_h = anchor.cy, max(48, anchor.height)
        else:
            clickable = [n for n in hierarchy.all_nodes if n.clickable and n.area > 0]
            assert clickable, "No encontré cards en el carrusel"
            anchor = max(clickable, key=lambda n: n.cy)
            row_cy, row_h = anchor.cy, max(48, anchor.height)
        min_w, max_w = 0.12 * hierarchy.screen_w, 0.95 * hierarchy.screen_w
    cards = [
        n
        for n in hierarchy.all_nodes
        if n.clickable
        and n.area > 0
        and abs(n.cy - row_cy) <= row_h
        and min_w <= n.width <= max_w
    ]
    cards.sort(key=lambda n: n.x1)
    named = []
    for card in cards:
        labels = [
            t
            for t in hierarchy.all_nodes
            if t.text
            and card.x1 <= t.cx <= card.x2
            and card.y1 <= t.cy <= card.y2
            and not SET_COUNT.match(t.text.strip())
            and not t.text.strip().lower().startswith(("tiempo", "time"))
        ]
        named.append((card, labels[0].text.strip() if labels else ""))
    return named


def _long_press_drag(adb, x1, y1, x2, y2):
    """DOWN, mantener > timeout de long-press, MOVE en pasos, UP. Devuelve el modo usado."""
    down = adb._run(["shell", "input", "motionevent", "DOWN", str(x1), str(y1)], check=False)
    if down.returncode != 0 or "unknown" in (down.stdout + down.stderr).lower():
        # Fallback: swipe lento (el hold inicial de motionevent no está disponible).
        adb._run(["shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), "1400"])
        return "swipe"
    time.sleep(0.9)
    steps = 8
    for i in range(1, steps + 1):
        mx = int(x1 + (x2 - x1) * i / steps)
        my = int(y1 + (y2 - y1) * i / steps)
        adb._run(["shell", "input", "motionevent", "MOVE", str(mx), str(my)], check=False)
        time.sleep(0.05)
    time.sleep(0.15)
    adb._run(["shell", "input", "motionevent", "UP", str(x2), str(y2)], check=False)
    return "motionevent"


def _ensure_session(driver):
    h = driver.dump_hierarchy()
    # "volumen|kg|series" también está en HOME: detectar la card por el check.
    if h.find_nodes(SELECTORS["complete_set_btn"]):
        return
    driver.tap_text(SELECTORS["hero_start_cta"])
    h = driver.dump_hierarchy()
    if h.find_nodes(PRE_START_SKIP):
        driver.tap_text(PRE_START_SKIP, scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)
    h = driver.dump_hierarchy()
    if h.find_nodes(SKIP_WARMUPS):
        driver.tap_node(h, h.find_nodes(SKIP_WARMUPS)[0])
        driver.wait_for(SELECTORS["complete_set_btn"])


def flow_issue_27(driver) -> None:
    _ensure_session(driver)

    before = _cards(driver.dump_hierarchy())
    assert len(before) >= 2, f"Carrusel con menos de 2 ejercicios: {[n for _, n in before]}"
    names_before = [name for _, name in before]
    # Sin nombres no hay forma de probar el reordenamiento: dos "" compararían igual.
    assert all(names_before), (
        f"No se pudo leer el nombre de las cards del carrusel: {names_before}; "
        "el assert de orden sería vacío"
    )
    assert names_before[0] != names_before[1], (
        f"Las dos primeras cards comparten nombre ({names_before[0]!r}); el orden no es observable"
    )
    first_before, second_before = before[0][1], before[1][1]
    card_a, card_b = before[0][0], before[1][0]

    # Gap compacto: medido entre bounds de cards consecutivas.
    gap_px = card_b.x1 - card_a.x2
    assert gap_px >= 0, f"Cards superpuestas: gap {gap_px}px"
    assert gap_px <= 0.12 * card_a.width, (
        f"Gap no compacto: {gap_px}px sobre card de {card_a.width}px "
        f"(esperado <= 12%)"
    )

    # Arrastrar la primera card una posición a la derecha.
    _long_press_drag(
        driver.adb,
        card_a.cx,
        card_a.cy,
        card_a.cx + (card_b.cx - card_a.cx),
        card_a.cy,
    )
    time.sleep(0.8)

    after = _cards(driver.dump_hierarchy())
    assert len(after) >= 2, "El carrusel perdió cards después del drag"
    order_after = [name for _, name in after]
    assert order_after[0] == second_before and order_after[1] == first_before, (
        f"El long-press drag no reordenó: antes={[first_before, second_before]}, "
        f"después={order_after[:2]}"
    )

    # Persistencia: force-stop + relanzar y volver a la sesión activa.
    driver.adb._run(["shell", "am", "force-stop", PACKAGE_ID])
    driver.adb._run(["shell", "am", "start", "-W", "-n", MAIN_ACTIVITY])
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=20)
    hierarchy = driver.dump_hierarchy()
    if not hierarchy.find_nodes(r"^descartar$|^discard$"):
        driver.tap_text(r"continuar|reanudar|resume", scroll_if_needed=False)
    driver.wait_for(r"^descartar$|^discard$", timeout_s=15.0)
    if driver.dump_hierarchy().find_nodes(SELECTORS["skip_rest_btn"]):
        driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)

    # Esperar a que el carrusel vuelva a componerse tras restaurar la sesión.
    persisted: list[str] = []
    deadline = time.monotonic() + 12.0
    while time.monotonic() < deadline:
        try:
            cards = _cards(driver.dump_hierarchy())
        except AssertionError:
            # Reintento de sondeo: tras relanzar, el carrusel puede no estar compuesto aún.
            # No es un falso verde: al vencer el deadline la aserción de persistencia falla.
            cards = []
        if len(cards) >= 2:
            persisted = [name for _, name in cards]
            break
        time.sleep(0.4)
    assert persisted[:2] == order_after[:2], (
        f"El orden no persistió tras relanzar: esperado={order_after[:2]}, "
        f"obtenido={persisted[:2]}"
    )
