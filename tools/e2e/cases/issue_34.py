"""E2E case for issue #34: dropset desde la card de serie actual.

Requiere una sesión recién iniciada desde la rutina de hoy (el flow `workout` base
es quien deja la rutina creada). El caso arranca su propia sesión para no depender
del estado final de los flows base.

Recorrido:
1. Serie padre 40x10 completada.
2. "Drop" -> diálogo precargado con la recomendación (90%) -> se cambia a 30.
3. El drop aparece enfocado (`Drop 1`), reps vacío, peso precargado; completarlo NO abre descanso.
4. Segundo drop 20 (`Drop 2`), completar.
5. Volumen 760 kg (o 1520 en por mancuerna), 1 serie efectiva y el historial muestra "Drop".
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import SELECTORS, reset_app

DROP_PILL = r"^drop$"
DROP_DIALOG_TITLE = r"drop\s+set"
ADD_DROP_BTN = r"agregar\s+drop|add\s+drop"
PRE_WORKOUT_SKIP = r"omitir|skip"


def _discard_active_workout(driver) -> bool:
    h = driver.dump_hierarchy()
    if not h.find_nodes(r"^descartar$"):
        return False
    driver.tap_text(r"^descartar$", scroll_if_needed=False)
    time.sleep(0.8)
    return True


def _resume_and_discard_if_needed(driver) -> None:
    h = driver.dump_hierarchy()
    if not h.find_nodes(r"^continuar|^resume"):
        return
    driver.tap_text(r"^continuar|^resume", scroll_if_needed=False)
    time.sleep(0.8)
    _discard_active_workout(driver)
    _go_home(driver)


def _go_home(driver) -> None:
    for _ in range(4):
        if driver.dump_hierarchy().find_nodes(SELECTORS["hero_today_routine"]):
            return
        if _discard_active_workout(driver):
            continue
        driver.press_back()
    driver.wait_for(SELECTORS["hero_today_routine"])


def _start_session(driver) -> None:
    _go_home(driver)
    _resume_and_discard_if_needed(driver)
    driver.tap_text(SELECTORS["hero_start_cta"], scroll_if_needed=False)
    time.sleep(0.6)
    if driver.dump_hierarchy().find_nodes(r"antes\s+de\s+arrancar|before\s+you\s+start"):
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    # "volumen|kg|series" también aparece en HOME: esperar el control de la card activa.
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)
    h = driver.dump_hierarchy()
    skip_warmups = h.find_nodes(r"saltear|skip\s+warmups?")
    if skip_warmups:
        driver.tap_node(h, skip_warmups[0])
        driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=12.0)


def _working_set_focused(driver) -> bool:
    # La etiqueta de posición es "Serie N de M"; las pills de navegación son "Serie N".
    texts = [(n.text or "").strip() for n in driver.dump_hierarchy().all_nodes]
    return any(re.match(r"^serie\s+\d+\s+de\s+\d+", t, re.IGNORECASE) for t in texts)


def _ensure_working_set(driver) -> None:
    """Avanza sobre las pills de calentamiento hasta dejar enfocada la primera serie efectiva."""
    for _ in range(8):
        if _working_set_focused(driver):
            return
        h = driver.dump_hierarchy()
        next_hits = h.find_nodes(r"serie\s+siguiente|next\s+set", match_attr="content-desc")
        if not next_hits:
            break
        driver.tap_node(h, next_hits[0])
    assert _working_set_focused(driver), "No se pudo dejar una serie efectiva enfocada"


def _card_inputs(driver):
    h = driver.dump_hierarchy()
    done = h.find_nodes(SELECTORS["complete_set_btn"])
    assert done, "No hay card de serie activa"
    inputs = h.find_card_inputs(done[0])
    assert len(inputs) >= 2, f"Se esperaban kg/reps en la card, hay {len(inputs)}"
    return inputs


def _log_parent(driver) -> None:
    inputs = _card_inputs(driver)
    driver.enter_text(inputs[0], "40")
    driver.enter_text(inputs[1], "10")
    h = driver.dump_hierarchy()
    driver.tap_node(h, h.find_nodes(SELECTORS["complete_set_btn"])[0])
    driver.wait_for(SELECTORS["skip_rest_btn"])
    driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)


def _dialog_weight_field(driver):
    h = driver.dump_hierarchy()
    titles = h.find_nodes(DROP_DIALOG_TITLE)
    assert titles, "El diálogo Drop set no se abrió"
    fields = [n for n in h.all_nodes if n.editable and n.enabled and n.cy > titles[0].cy]
    assert fields, "El diálogo Drop set no tiene campo de peso"
    return min(fields, key=lambda n: n.cy)


def _add_drop(driver, new_weight: str, expected_label: str, parent_weight: float) -> None:
    driver.tap_text(DROP_PILL, scroll_if_needed=False)
    driver.wait_for(DROP_DIALOG_TITLE)
    field = _dialog_weight_field(driver)
    raw = (field.text or "").strip().replace(",", ".")
    assert raw, "La recomendación de drop no quedó precargada"
    recommended = float(raw)
    assert 0.0 < recommended < parent_weight, (
        f"La recomendación {recommended} debe ser menor que el padre {parent_weight}"
    )
    driver.enter_text(field, new_weight)
    driver.tap_text(ADD_DROP_BTN, scroll_if_needed=False)
    driver.wait_for(expected_label)


def _complete_current(driver, reps: str) -> None:
    inputs = _card_inputs(driver)
    assert (inputs[1].text or "").strip() == "", "El drop nuevo debe tener reps vacías"
    driver.enter_text(inputs[1], reps)
    h = driver.dump_hierarchy()
    driver.tap_node(h, h.find_nodes(SELECTORS["complete_set_btn"])[0])


def _assert_no_rest(driver, wait_s: float = 1.2) -> None:
    time.sleep(wait_s)
    assert not driver.dump_hierarchy().find_nodes(SELECTORS["skip_rest_btn"]), (
        "Completar un drop no debe abrir descanso"
    )


def _wait_header(driver, volume, series: str, timeout_s: float = 10.0) -> None:
    volumes = (volume,) if isinstance(volume, str) else tuple(volume)
    deadline = time.monotonic() + timeout_s
    last = ""
    while time.monotonic() < deadline:
        h = driver.dump_hierarchy()
        nodes = h.find_nodes(SELECTORS["live_volume_bar"])
        last = " ".join((n.text or "") for n in nodes)
        if any(re.search(rf"\b{re.escape(v)}\b", last) for v in volumes) and re.search(
            rf"\b{re.escape(series)}\s+series\b", last
        ):
            return
        time.sleep(0.4)
    raise AssertionError(f"Header esperado {volumes} kg y {series} serie(s); visto: [{last}]")


def _find_by_small_scroll(driver, pattern: str, max_steps: int = 10) -> bool:
    """Scroll corto: el swipe completo de UiDriver puede saltarse las filas de drops."""
    for _ in range(max_steps):
        h = driver.dump_hierarchy()
        if h.find_nodes(pattern):
            return True
        x = h.screen_w // 2
        y1 = int(h.screen_h * 0.62)
        y2 = y1 - int(h.screen_h * 0.18)
        driver.adb._run(["shell", "input", "swipe", str(x), str(y1), str(x), str(y2), "250"])
        time.sleep(0.3)
    return bool(driver.dump_hierarchy().find_nodes(pattern))


def _finish_and_home(driver) -> None:
    driver.tap_text(SELECTORS["finish_workout_btn"], scroll_if_needed=False)
    h_confirm = driver.dump_hierarchy()
    if h_confirm.find_nodes(SELECTORS["save_btn"]):
        driver.tap_text(SELECTORS["save_btn"], scroll_if_needed=False)
    driver.wait_for(SELECTORS["session_summary"])
    if driver.dump_hierarchy().find_nodes(SELECTORS["close_btn"]):
        driver.tap_text(SELECTORS["close_btn"], scroll_if_needed=False)
    for _ in range(4):
        h = driver.dump_hierarchy()
        if h.find_nodes(r"c[oó]mo\s+cargabas|cargabas\s+tus\s+pesos"):
            apply_nodes = h.find_nodes(r"^aplicar$")
            if apply_nodes:
                driver.tap_node(h, apply_nodes[0])
                continue
        if h.find_nodes(r"actualizar\s+rutina\?"):
            once_nodes = h.find_nodes(r"solo\s+por\s+esta\s+vez|just\s+this\s+time")
            if once_nodes:
                driver.tap_node(h, once_nodes[0])
                continue
        break
    _go_home(driver)


def flow_issue_34(driver) -> None:
    """Drops encadenados sobre una serie padre, sin descanso ni serie efectiva extra."""
    reset_app(driver)
    _start_session(driver)
    _ensure_working_set(driver)
    _log_parent(driver)

    # Volver a la serie padre completada antes de agregar el primer drop.
    if not driver.dump_hierarchy().find_nodes(DROP_PILL):
        driver.tap_text(r"^serie\s*1$", scroll_if_needed=False)

    _add_drop(driver, "30", r"drop\s*1", parent_weight=40.0)
    _complete_current(driver, "10")
    _assert_no_rest(driver)

    _add_drop(driver, "20", r"drop\s*2", parent_weight=30.0)
    _complete_current(driver, "3")
    _assert_no_rest(driver)

    # 760 kg en modo total; 1520 kg si la carga está en "por mancuerna".
    _wait_header(driver, volume=("760", "1520"), series="1")

    _finish_and_home(driver)
    driver.tap_text(SELECTORS["card_history"])
    driver.wait_for(SELECTORS["chart_metrics"])
    # El detalle de series vive detrás de "Expand": la primera tarjeta es la sesión recién hecha.
    driver.tap_text(r"^expand$|^expandir$", scroll_if_needed=False)
    assert _find_by_small_scroll(driver, r"drop"), "El historial debe mostrar el drop"
