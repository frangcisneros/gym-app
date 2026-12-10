"""E2E para #28 y el pedido 5b (preferencia "Anotar calentamientos").

Cubre:

1. Con `logWarmupSets` apagado, iniciar rutina no muestra controles ni textos de
   calentamiento (pill "Calent.", aviso de pendientes, "Saltear").
2. Al prender la preferencia y reiniciar la rutina, los controles vuelven.
3. Agregar un ejercicio a mitad de sesión desde el carrusel deja sus campos de
   peso/reps vacíos (no precarga 50/11 de la sesión anterior).
4. Completar una serie y avanzar (saltando el descanso) deja el siguiente input
   vacío y la guía anterior como texto secundario ("ant. ...").

La preferencia se cambia por UI (Ajustes > Anotar calentamientos) y se restaura
al valor original al terminar. Si el dispositivo no expone el estado `checked`
del Switch en el dump de UIAutomator, el caso falla con un mensaje explícito:
en ese caso hay que apagar/prender "Anotar calentamientos" a mano, relanzar y
volver a correr el caso.
"""

from __future__ import annotations

import re
import sys
import time

from adb_e2e_verify import SELECTORS, reset_app

LOG_WARMUP_TITLE = r"anotar\s+calentamientos|log\s+warm-?up"
WARMUP_UI = (
    r"marcar\s+calentamiento|quitar\s+calentamiento|calent\.|"
    r"pending\s+warmups|calentamientos\s+pendientes|saltear\s+calentamientos"
)
PRE_WORKOUT = r"antes\s+de\s+arrancar|before\s+you\s+start"
PRE_WORKOUT_SKIP = r"^omitir$|^skip$"
ADD_CARD = r"agregar\s+ejercicio|add\s+exercise"
PICKER_SEARCH = r"buscar\s*\(es\s*/\s*en\)|search\s*\(en\s*/\s*es\)"
NEXT_SET = r"serie\s+siguiente|next\s+set"
# Candidatos: se elige el primero que NO esté ya en la sesión, así el agregado es real.
NEW_EXERCISE_CANDIDATES = (
    ("press de banca", r"press de banca|bench press"),
    ("remo con barra", r"remo con barra|barbell row"),
    ("curl en polea", r"curl en polea|cable curl"),
    ("gemelos de pie", r"gemelos de pie|standing calf"),
    ("face pull", r"face pull"),
)


def _pick_new_exercise(driver) -> str:
    hierarchy = driver.dump_hierarchy()
    names = " ".join(
        (n.text or "") + " " + (n.content_desc or "") for n in hierarchy.all_nodes
    )
    for _, pattern in NEW_EXERCISE_CANDIDATES:
        if not re.search(pattern, names, re.IGNORECASE):
            return pattern
    return NEW_EXERCISE_CANDIDATES[0][1]


def _dump(driver):
    return driver.dump_hierarchy()


DETAIL_CLOSE = r"^cerrar$|^close$"


def _close_overlay(driver) -> bool:
    """Cierra el detalle de ejercicio si quedó abierto (no es parte del caso)."""
    hierarchy = _dump(driver)
    hits = hierarchy.find_nodes(DETAIL_CLOSE)
    if not hits:
        return False
    driver.tap_node(hierarchy, hits[0])
    time.sleep(0.4)
    return True


def _wait_main_panel(driver, timeout_s: float = 12.0) -> None:
    hierarchy = _dump(driver)
    if hierarchy.find_nodes(SELECTORS["hero_today_routine"]):
        return
    # Un detalle abierto tapa el panel: cerrarlo y seguir mirando.
    if _close_overlay(driver):
        hierarchy = _dump(driver)
        if hierarchy.find_nodes(SELECTORS["hero_today_routine"]):
            return
    # Descartar una sesión deja la app en la pantalla Entreno (vacía): volver a HOME.
    if hierarchy.find_nodes(r"iniciar\s+entreno\s+libre|start\s+empty\s+workout"):
        driver.press_back()
        time.sleep(0.5)
    deadline = time.monotonic() + timeout_s
    while True:
        hierarchy = _dump(driver)
        if hierarchy.find_nodes(SELECTORS["hero_today_routine"]):
            return
        if time.monotonic() >= deadline:
            raise AssertionError("No se pudo volver al panel principal")
        if not _close_overlay(driver):
            driver.swipe_vertical(down=False)
            time.sleep(0.3)


def _discard_active_workout(driver) -> None:
    if _close_overlay(driver):
        time.sleep(0.3)
    hierarchy = _dump(driver)
    # "volumen|kg|series" también está en HOME: la sesión se detecta por sus controles.
    in_session = bool(
        hierarchy.find_nodes(SELECTORS["complete_set_btn"])
        or hierarchy.find_nodes(SELECTORS["skip_rest_btn"])
        or hierarchy.find_nodes(r"^descartar$|^discard$")
    )
    if not in_session:
        return
    if hierarchy.find_nodes(SELECTORS["skip_rest_btn"]):
        driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
        time.sleep(0.3)
        hierarchy = _dump(driver)
    discard = hierarchy.find_nodes(r"^descartar$|^discard$")
    assert discard, "La sesión activa no muestra el botón Descartar"
    driver.tap_node(hierarchy, discard[0])
    _wait_main_panel(driver)


def _settings_row(driver):
    """Devuelve (hierarchy, título, switch) de la fila 'Anotar calentamientos'."""
    driver.scroll_to_find(LOG_WARMUP_TITLE, max_swipes=10)
    hierarchy = _dump(driver)
    titles = hierarchy.find_nodes(LOG_WARMUP_TITLE)
    assert titles, "No se encontró el ajuste 'Anotar calentamientos'"
    title = titles[-1]
    row_tol = max(48, title.height)
    switches = [
        n
        for n in hierarchy.all_nodes
        if "switch" in n.clazz.lower()
        and abs(n.cy - title.cy) <= row_tol
        and n.width > 0
    ]
    if not switches:
        switches = [
            n
            for n in hierarchy.all_nodes
            if n.clickable
            and abs(n.cy - title.cy) <= row_tol
            and n.x1 >= int(hierarchy.screen_w * 0.6)
        ]
    assert switches, "No se encontró el Switch de 'Anotar calentamientos' en el dump"
    return hierarchy, title, max(switches, key=lambda n: n.area)


def _open_settings(driver) -> None:
    driver.tap_text(SELECTORS["card_settings"], scroll_if_needed=True)
    driver.scroll_to_find(LOG_WARMUP_TITLE, max_swipes=10)


def _read_log_warmups(driver) -> bool:
    _open_settings(driver)
    _, _, switch = _settings_row(driver)
    driver.press_back()
    _wait_main_panel(driver)
    return switch.checked


def _set_log_warmups(driver, desired: bool) -> None:
    _open_settings(driver)
    hierarchy, _, switch = _settings_row(driver)
    if switch.checked != desired:
        driver.tap_node(hierarchy, switch)
        time.sleep(0.4)
        hierarchy, _, switch = _settings_row(driver)
    assert switch.checked == desired, (
        "No se pudo cambiar 'Anotar calentamientos' desde la UI. "
        f"Estado esperado: {desired}. Si el dump no expone checked, hacelo manual."
    )
    driver.press_back()
    _wait_main_panel(driver)


def _leave_dialogs(driver) -> None:
    hierarchy = _dump(driver)
    for pattern in (r"^permitir$|^allow$", r"^esperar$|^wait$"):
        hits = hierarchy.find_nodes(pattern)
        if hits:
            driver.tap_node(hierarchy, hits[0])
            time.sleep(0.4)
            return


def _start_routine(driver) -> None:
    _wait_main_panel(driver)
    driver.tap_text(SELECTORS["hero_start_cta"])
    try:
        driver.wait_for(PRE_WORKOUT, timeout_s=4.0)
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    except AssertionError:
        # Opcional a propósito: el sheet "antes de arrancar" no aparece cuando la rutina
        # no tiene calentamientos pendientes. La sesión se valida con complete_set_btn abajo.
        pass
    # "volumen|kg|series" también aparece en HOME: esperar un control exclusivo de sesión.
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=12.0)
    _leave_dialogs(driver)


def _assert_no_warmup_ui(driver) -> None:
    hierarchy = _dump(driver)
    hits = hierarchy.find_nodes(WARMUP_UI)
    assert not hits, (
        "Con logWarmupSets apagado no debe haber controles/textos de calentamiento: "
        + ", ".join((n.text or n.content_desc) for n in hits)
    )


def _assert_warmup_ui(driver) -> None:
    hierarchy = _dump(driver)
    assert hierarchy.find_nodes(WARMUP_UI) or hierarchy.find_nodes(SELECTORS["set_type_warmup_on"]), (
        "Con logWarmupSets prendido deben volver los controles de calentamiento"
    )


def _card_inputs(driver):
    hierarchy = _dump(driver)
    completes = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
    assert completes, "No se encontró la card de la serie activa"
    inputs = hierarchy.find_card_inputs(completes[0])
    assert len(inputs) >= 2, f"Se esperaban 2 inputs (peso/reps), hay {len(inputs)}"
    return hierarchy, inputs


def _swipe_carousel_left(driver) -> None:
    hierarchy = _dump(driver)
    y = int(hierarchy.screen_h * 0.90)
    x1 = int(hierarchy.screen_w * 0.85)
    x2 = int(hierarchy.screen_w * 0.15)
    driver.adb._run(["shell", "input", "swipe", str(x1), str(y), str(x2), str(y), "250"])
    time.sleep(0.4)


def _add_exercise(driver, pattern: str) -> None:
    hierarchy = _dump(driver)
    # Solo la fila del carrusel: el texto "Agregar ejercicio" también vive en el estado vacío.
    cards = hierarchy.find_nodes(ADD_CARD, in_y_fraction=(0.8, 1.0))
    for _ in range(6):
        if cards:
            break
        _swipe_carousel_left(driver)
        hierarchy = _dump(driver)
        cards = hierarchy.find_nodes(ADD_CARD, in_y_fraction=(0.8, 1.0))
    assert cards, "No se encontró la card '+ Agregar' del carrusel"
    driver.tap_node(hierarchy, max(cards, key=lambda n: n.cy))
    driver.wait_for(PICKER_SEARCH)
    hierarchy = _dump(driver)
    editables = [n for n in hierarchy.all_nodes if n.editable]
    assert editables, "El selector de ejercicios no tiene campo de búsqueda"
    driver.enter_text(editables[0], pattern.split("|")[0])
    driver.wait_for(pattern)
    hierarchy = _dump(driver)
    options = [n for n in hierarchy.find_nodes(pattern) if not n.editable]
    assert options, f"No apareció el ejercicio {pattern!r} en el selector"
    driver.tap_node(hierarchy, max(options, key=lambda n: n.cy))
    # Control exclusivo de la sesión: "volumen|kg|series" también existe en HOME.
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=12.0)


def _swipe_carousel_right(driver) -> None:
    hierarchy = _dump(driver)
    y = int(hierarchy.screen_h * 0.90)
    x1 = int(hierarchy.screen_w * 0.15)
    x2 = int(hierarchy.screen_w * 0.85)
    driver.adb._run(["shell", "input", "swipe", str(x1), str(y), str(x2), str(y), "250"])
    time.sleep(0.4)


def _focus_exercise(driver, pattern: str) -> None:
    """Enfoca el ejercicio agregado. Nunca toca el título de la card (abre el detalle)."""
    for attempt in range(6):
        hierarchy = _dump(driver)
        if hierarchy.find_nodes(r"^cerrar$|^close$"):
            _close_overlay(driver)
            continue
        # La app puede enfocar el ejercicio recién agregado sin tocar el carrusel.
        if hierarchy.find_nodes(SELECTORS["complete_set_btn"]) and hierarchy.find_nodes(
            pattern, in_y_fraction=(0.0, 0.45)
        ):
            return
        # Solo la fila del carrusel: el título de la card está arriba y es clickable.
        hits = hierarchy.find_nodes(pattern, in_y_fraction=(0.75, 1.0))
        if hits:
            driver.tap_node(hierarchy, max(hits, key=lambda n: n.cy))
            time.sleep(0.5)
            return
        if attempt % 2 == 0:
            _swipe_carousel_right(driver)
        else:
            _swipe_carousel_left(driver)
    raise AssertionError(f"No se encontró ni enfocó el ejercicio {pattern!r} tras agregarlo")


def _assert_inputs_empty(driver) -> None:
    _, inputs = _card_inputs(driver)
    leftovers = [(n.text or "").strip() for n in inputs if (n.text or "").strip()]
    assert not leftovers, f"Los inputs deben estar vacíos, quedaron: {leftovers}"


def flow_issue_28_5b(driver) -> None:
    """Verifica la UI de logWarmupSets y la guía anterior como texto secundario."""
    _discard_active_workout(driver)
    _wait_main_panel(driver)
    original = _read_log_warmups(driver)

    try:
        _set_log_warmups(driver, False)
        _start_routine(driver)
        _assert_no_warmup_ui(driver)

        _discard_active_workout(driver)
        _set_log_warmups(driver, True)
        _start_routine(driver)
        _assert_warmup_ui(driver)

        # Ejercicio agregado a mitad de sesión: sus series nacen en 0/0, sin precarga.
        pattern = _pick_new_exercise(driver)
        _add_exercise(driver, pattern)
        _focus_exercise(driver, pattern)
        _assert_inputs_empty(driver)

        # Completar la serie y avanzar/saltar descanso.
        hierarchy, inputs = _card_inputs(driver)
        driver.enter_text(inputs[0], "60")
        hierarchy, inputs = _card_inputs(driver)
        driver.enter_text(inputs[1], "8")
        hierarchy, _ = _card_inputs(driver)
        completes = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
        driver.tap_node(hierarchy, completes[0])

        try:
            driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=5.0)
            driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
        except AssertionError:
            # Opcional: sin descanso la app puede auto-avanzar. El objetivo del caso es el
            # input vacío del set siguiente, que se valida (o se navega) justo después.
            pass

        # Si no hubo auto-avance, mover manualmente a la serie siguiente.
        hierarchy, inputs = _card_inputs(driver)
        if any((n.text or "").strip() for n in inputs):
            nexts = hierarchy.find_nodes(NEXT_SET, match_attr="content-desc")
            assert nexts, "No se pudo avanzar a la serie siguiente"
            driver.tap_node(hierarchy, nexts[0])
            time.sleep(0.4)

        _assert_inputs_empty(driver)
        hierarchy = _dump(driver)
        assert hierarchy.find_nodes(r"ant\.\s*\d"), (
            "La guía del set anterior debe ser texto secundario explícito ('ant. ...')"
        )
    finally:
        had_error = sys.exc_info()[0] is not None
        try:
            _discard_active_workout(driver)
            _wait_main_panel(driver)
            _set_log_warmups(driver, original)
        except Exception as exc:
            # Si el caso ya falló, no tapar la causa con un fallo de limpieza.
            if not had_error:
                raise
            print(f"[28_5b] limpieza: {exc}")
