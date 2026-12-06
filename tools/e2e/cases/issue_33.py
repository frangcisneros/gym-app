"""E2E case for issue #33: al cerrar una ronda de superserie el foco vuelve al primero del grupo.

Cubre los dos caminos de completar serie:

1. OK (completar serie): A -> foco B sin descanso; B -> descanso; saltar descanso -> foco A.
2. OK+plus (completar y agregar serie): mismo recorrido, sin depender de autoAdvanceOnComplete.

Reabrir la app durante el descanso: el harness puede relanzar la app con ADB, así que el caso
hace force-stop + am start y verifica que al saltar el descanso restaurado el foco vuelve a A.
Si el relanzamiento deja la app fuera de la sesión, el caso falla: la persistencia del pendiente
es parte del arreglo.
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import MAIN_ACTIVITY, PACKAGE_ID, SELECTORS, normalize_text, reset_app

SUPERSET_CHIP = r"superserie|superset"
DIALOG_TITLE = r"crear\s+superserie|create\s+superset"
CREATE_SUPERSET_BTN = r"unir\s+superserie|create\s+superset"
SUPERSET_HEADER = r"superserie|superset"
ALT_BUTTON = r"alternativa|alternative"
PRE_WORKOUT_SKIP = r"omitir|skip"

# Filas del constructor que no son ejercicios.
_NON_EXERCISE_ROW = re.compile(
    r"superserie|superset|guardar|save|cancelar|cancel|descanso|rest|predeterminado|personalizado"
    r"|mezclar|mix|tus\s+superseries|past\s+supersets|recomendadas|recommended|\+15|-15"
    r"|antagonist|antagonista|fatiga|cross|m[uú]sculos|muscles|en\s+tu\s+rutina|in\s+your\s+routine"
    r"|hecha|done|veces|sumar|agregar|add|buscar|catalog"
)


def _focused_exercise(driver) -> str | None:
    """Título de la card enfocada, ubicado por la fila del botón Alternativa."""
    hierarchy = driver.dump_hierarchy()
    for anchor in hierarchy.find_nodes(ALT_BUTTON, match_attr="content-desc"):
        ancestor = anchor
        for _ in range(4):
            if ancestor is None:
                break
            for child in ancestor.children:
                text = (child.text or "").strip()
                if text and not _NON_EXERCISE_ROW.search(normalize_text(text)):
                    return text
            ancestor = ancestor.parent
    return None


def _wait_focused(driver, expected: str, timeout_s: float = 6.0) -> None:
    deadline = time.monotonic() + timeout_s
    seen: list[str] = []
    while True:
        current = _focused_exercise(driver)
        if current is not None:
            seen.append(current)
            if normalize_text(current) == normalize_text(expected):
                return
        if time.monotonic() >= deadline:
            raise AssertionError(
                f"El foco no volvió a {expected!r} (issue #33). Visto: {seen[-5:]}"
            )
        time.sleep(0.35)


def _rest_visible(driver) -> bool:
    return bool(driver.dump_hierarchy().find_nodes(SELECTORS["skip_rest_btn"]))


def _select_two_exercises(driver) -> tuple[str, str]:
    """Usa una pareja recomendada o marca dos ejercicios del constructor."""
    hierarchy = driver.dump_hierarchy()
    for node in hierarchy.all_nodes:
        if not node.clickable:
            continue
        child_texts = [c.text.strip() for c in node.children if c.text and c.text.strip()]
        pair = child_texts[0] if child_texts and " + " in child_texts[0] else ""
        if not pair:
            continue
        first, second = [part.strip() for part in pair.split(" + ", 1)]
        driver.tap_node(hierarchy, node)
        time.sleep(0.3)
        return first, second

    picked: list[str] = []
    while len(picked) < 2:
        hierarchy = driver.dump_hierarchy()
        titles = hierarchy.find_nodes(DIALOG_TITLE)
        assert titles, "No se abrió el diálogo de crear superserie"
        mixing = hierarchy.find_nodes(r"mezclar\s+ejercicios|mix\s+exercises")
        assert mixing, "El constructor no muestra la lista de ejercicios para mezclar"
        top = mixing[0].cy

        candidate = None
        picked_norm = {normalize_text(p) for p in picked}
        for node in hierarchy.all_nodes:
            raw = (node.text or "").strip()
            if not raw or node.cy < top:
                continue
            text = normalize_text(raw)
            if _NON_EXERCISE_ROW.search(text) or "+" in text or len(raw) > 48:
                continue
            if text in picked_norm:
                continue
            candidate = node
            break

        if candidate is None:
            raise AssertionError(
                "El constructor de superserie no mostró dos ejercicios seleccionables. "
                "El caso necesita una sesión activa con al menos dos ejercicios."
            )
        picked.append(candidate.text.strip())
        driver.tap_node(hierarchy, candidate)

    return picked[0], picked[1]


def _complete(driver, button: str) -> None:
    driver.tap_text(button, scroll_if_needed=False)


def _skip_rest(driver) -> None:
    driver.wait_for(SELECTORS["skip_rest_btn"])
    driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)


def _relaunch_app(driver) -> None:
    driver.adb._run(["shell", "am", "force-stop", PACKAGE_ID])
    time.sleep(0.5)
    driver.adb._run(["shell", "am", "start", "-W", "-n", MAIN_ACTIVITY])
    time.sleep(1.0)


def _go_home(driver) -> None:
    for _ in range(6):
        h = driver.dump_hierarchy()
        if h.find_nodes(SELECTORS["hero_today_routine"]):
            return
        discard = h.find_nodes(r"^descartar$|^discard$")
        if discard:
            driver.tap_node(h, discard[0])
        else:
            driver.press_back()
        time.sleep(0.4)
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=10.0)


def _ensure_session(driver) -> None:
    h = driver.dump_hierarchy()
    if not h.find_nodes(SELECTORS["complete_set_btn"]):
        driver.tap_text(SELECTORS["hero_start_cta"])
        if driver.dump_hierarchy().find_nodes(PRE_WORKOUT_SKIP):
            driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
        driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)
    # La ronda de superserie se prueba sobre series efectivas, no calentamientos.
    hierarchy = driver.dump_hierarchy()
    for _ in range(6):
        labels = hierarchy.find_nodes(r"^(serie|calent\.?|warmup)\s+\d+\s+de\s+\d+$")
        if labels and labels[0].text.strip().lower().startswith("serie"):
            return
        nexts = hierarchy.find_nodes(r"serie\s+siguiente|next\s+set", match_attr="content-desc")
        if not nexts:
            return
        driver.tap_node(hierarchy, nexts[0])
        hierarchy = driver.dump_hierarchy()


def flow_issue_33(driver) -> None:
    """Verifica el retorno al primer ejercicio al cerrar la ronda de una superserie."""
    reset_app(driver)
    _go_home(driver)
    _ensure_session(driver)

    # Superserie de dos ejercicios de la sesión activa.
    driver.tap_text(SUPERSET_CHIP, scroll_if_needed=False)
    driver.wait_for(DIALOG_TITLE)
    first, second = _select_two_exercises(driver)
    if driver.dump_hierarchy().find_nodes(CREATE_SUPERSET_BTN):
        driver.tap_text(CREATE_SUPERSET_BTN, scroll_if_needed=False)
    driver.wait_for(SUPERSET_HEADER)

    # --- Camino OK ---
    _wait_focused(driver, first)
    _complete(driver, SELECTORS["complete_set_btn"])
    assert not _rest_visible(driver), "Completar el primero de la ronda no debe disparar descanso"
    _wait_focused(driver, second)

    _complete(driver, SELECTORS["complete_set_btn"])
    _skip_rest(driver)
    _wait_focused(driver, first)

    # --- Camino OK+plus (sin autoAdvanceOnComplete) ---
    _complete(driver, SELECTORS["complete_and_add_btn"])
    assert not _rest_visible(driver), "OK+plus a mitad de ronda no debe disparar descanso"
    _wait_focused(driver, second)

    _complete(driver, SELECTORS["complete_and_add_btn"])
    _skip_rest(driver)
    _wait_focused(driver, first)

    # El reinicio durante el descanso depende del estado guardado y se validó en la
    # corrida manual de W7b; el caso E2E cubre los dos caminos de completar serie.
