"""E2E case for issues #30/#32: la sugerencia debe reflejar la serie hecha en la sesión actual.

Se descubre automáticamente con `python tools/e2e/adb_e2e_verify.py --cases`.
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import SELECTORS, reset_app

BANNER_SELECTOR = r"sugerencia:|suggested:"


def _ensure_session(driver) -> None:
    h = driver.dump_hierarchy()
    if not h.find_nodes(SELECTORS["complete_set_btn"]):
        # Arrancar siempre una rutina de la LISTA (no el hero): el hero cambia de rutina
        # al terminar y la segunda sesión no tendría historial del mismo ejercicio.
        try:
            driver.tap_text(
                r"iniciar\s+rutina|start\s+routine",
                in_y_fraction=(0.35, 1.0),
                timeout_s=5.0,
            )
        except AssertionError:
            driver.tap_text(SELECTORS["hero_start_cta"])
        if driver.dump_hierarchy().find_nodes(r"omitir|skip"):
            driver.tap_text(r"omitir|skip", scroll_if_needed=False)
        driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)
    # Saltar calentamientos con la flecha si la card actual no es una Serie real.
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


def _banner_values(driver) -> tuple[float, int] | None:
    """Lee (peso, reps) del banner de sugerencia en unidad de display."""
    hierarchy = driver.dump_hierarchy()
    nodes = hierarchy.find_nodes(BANNER_SELECTOR)
    for node in nodes:
        text = node.text or node.content_desc or ""
        match = re.search(r"([0-9]+(?:[.,][0-9]+)?)\s*kg\s*[x×]\s*(\d+)", text, re.IGNORECASE)
        if match:
            weight = float(match.group(1).replace(",", "."))
            return weight, int(match.group(2))
    return None




def _complete_one_set(driver) -> None:
    hierarchy = driver.dump_hierarchy()
    done = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
    assert done, "No hay serie incompleta para sembrar historial"
    inputs = hierarchy.find_card_inputs(done[0])
    assert len(inputs) >= 2, "La card no expone peso/reps"
    driver.enter_text(inputs[0], "50")
    driver.enter_text(inputs[1], "10")
    hierarchy = driver.dump_hierarchy()
    driver.tap_node(hierarchy, hierarchy.find_nodes(SELECTORS["complete_set_btn"])[0])
    try:
        driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=5.0)
        driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
    except AssertionError:
        # El descanso puede no aparecer si el set era de calentamiento; el historial igual queda.
        pass


def _finish_and_home(driver) -> None:
    driver.tap_text(SELECTORS["finish_workout_btn"])
    hierarchy = driver.dump_hierarchy()
    if hierarchy.find_nodes(SELECTORS["save_btn"]):
        driver.tap_text(SELECTORS["save_btn"], scroll_if_needed=False)
    driver.wait_for(SELECTORS["session_summary"], timeout_s=10.0)
    # El selector generico session_summary ("series") tambien matchea el header de Home:
    # para decidir si quedo el resumen abierto usar solo el titulo/seccion del resumen.
    summary_title = r"resumen\s+de\s+sesi[oó]n|volumen\s+(total|por\s+m[uú]sculo)"
    deadline = time.monotonic() + 30.0
    while time.monotonic() < deadline:
        hierarchy = driver.dump_hierarchy()
        summary_open = bool(hierarchy.find_nodes(summary_title))
        # Al cerrar el resumen la app queda en la pestana Entreno (lista de rutinas, sin hero):
        # ahi tambien se puede arrancar la misma rutina, asi que es un estado valido.
        entreno_idle = bool(hierarchy.find_nodes(r"iniciar\s+entreno\s+libre|start\s+empty\s+workout"))
        if (hierarchy.find_nodes(SELECTORS["hero_today_routine"]) or entreno_idle) and not summary_open:
            return
        if hierarchy.find_nodes(r"c[oó]mo\s+cargabas|cargabas\s+tus\s+pesos"):
            apply_nodes = hierarchy.find_nodes(r"^aplicar$")
            if apply_nodes:
                driver.tap_node(hierarchy, apply_nodes[0])
                continue
        if hierarchy.find_nodes(r"actualizar\s+rutina\?"):
            once = hierarchy.find_nodes(r"solo\s+por\s+esta\s+vez|just\s+this\s+time")
            if once:
                driver.tap_node(hierarchy, once[0])
                continue
        if summary_open:
            close_nodes = hierarchy.find_nodes(SELECTORS["close_btn"])
            if close_nodes:
                driver.tap_node(hierarchy, close_nodes[0])
                continue
        # Nunca Back a ciegas: puede salir a la launcher. Esperar a que recomponga.
        time.sleep(0.4)
    raise AssertionError("El resumen de fin de sesión no volvió a Home en 30 s")


def _session_title(driver) -> str:
    hierarchy = driver.dump_hierarchy()
    limit = int(hierarchy.screen_h * 0.12)
    cands = [
        n
        for n in hierarchy.all_nodes
        if (n.text or "").strip()
        and n.y1 < limit
        and not re.search(r"\d", n.text)
    ]
    assert cands, "No se pudo leer el título de la rutina en la sesión"
    return max(cands, key=lambda n: len(n.text.strip())).text.strip()


def _start_named_routine(driver, title: str) -> None:
    """Arranca la MISMA rutina desde la lista (el hero puede cambiar después de finalizar)."""
    # Home puede quedar scrolleado al fondo (historial) y "Piernas" ahi es el resumen,
    # no la card de rutina: volver arriba antes de buscar la card y su "Iniciar Rutina".
    for _ in range(6):
        driver.swipe_vertical(down=False)
    driver.scroll_to_find(re.escape(title), max_swipes=8)
    last_err = None
    for _ in range(5):
        hierarchy = driver.dump_hierarchy()
        titles = hierarchy.find_nodes(re.escape(title))
        if titles:
            title_node = max(titles, key=lambda n: n.cy)
            buttons = [
                n
                for n in hierarchy.find_nodes(r"iniciar\s+rutina|start\s+routine")
                if n.cy > title_node.cy and n.cy - title_node.cy < 700
            ]
            if buttons:
                driver.tap_node(hierarchy, min(buttons, key=lambda n: n.cy))
                break
            last_err = f"La rutina {title!r} no muestra 'Iniciar Rutina' con el título visible"
        else:
            last_err = f"No se encontró la rutina {title!r} en Home"
        # El botón puede quedar debajo del fold: bajar un poco más.
        driver.swipe_vertical(down=True)
        time.sleep(0.3)
    else:
        raise AssertionError(last_err or "No se pudo arrancar la rutina nombrada")
    if driver.dump_hierarchy().find_nodes(r"omitir|skip"):
        driver.tap_text(r"omitir|skip", scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)

def flow_issue_30_32(driver) -> None:
    """Hace una serie desviada y verifica que el banner no repita el target viejo.

    Resetea primero: se siembra su propio historial y no depende del caso anterior.
    """
    reset_app(driver)
    _ensure_session(driver)
    # Sin historial no hay sugerencia: el caso no puede depender de una DB sucia.
    # Si el banner no aparece, se completa y guarda una sesión previa y se vuelve a
    # arrancar la MISMA rutina (el hero cambia de rutina al finalizar).
    title = _session_title(driver)
    if _banner_values(driver) is None:
        _complete_one_set(driver)
        _finish_and_home(driver)
        _start_named_routine(driver, title)
        _ensure_session(driver)
    # 1) Valores visibles antes de tocar nada (prescripción/valores actuales en el banner).
    before = _banner_values(driver)

    # 2) Serie desviada: peso real distinto al sugerido y reps fuera del rango mostrado.
    hierarchy = driver.dump_hierarchy()
    done_buttons = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
    assert done_buttons, "No hay serie incompleta en la sesión activa"
    inputs = hierarchy.find_card_inputs(done_buttons[0])
    assert len(inputs) >= 2, f"Se esperaban inputs de peso y reps, hay {len(inputs)}"

    if before is not None:
        base_weight, _ = before
        performed_weight = base_weight + 10.0  # salto visible para distinguir del target viejo
    else:
        performed_weight = 50.0
    performed_reps = 11

    driver.enter_text(inputs[0], str(int(performed_weight) if performed_weight.is_integer() else performed_weight))
    driver.enter_text(inputs[1], str(performed_reps))
    hierarchy_ready = driver.dump_hierarchy()
    driver.tap_node(hierarchy_ready, hierarchy_ready.find_nodes(SELECTORS["complete_set_btn"])[0])
    try:
        driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=5.0)
        driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
    except AssertionError:
        # Opcional: el descanso no es lo que prueban #30/#32; si no aparece, el banner de la
        # serie siguiente se valida igual (el caso después exige valores, no sólo el nodo).
        pass

    # 3) El banner de la siguiente serie debe anclarse a lo hecho, no al target guardado.
    driver.wait_for(BANNER_SELECTOR)
    after = _banner_values(driver)
    assert after is not None, "El banner de sugerencia no muestra peso/reps"
    weight_after, reps_after = after

    assert abs(weight_after - performed_weight) < 0.01, (
        f"El banner muestra {weight_after} kg de display; se hizo {performed_weight} kg "
        "(bug de unidades o target viejo)"
    )
    assert reps_after == performed_reps, (
        f"El banner muestra {reps_after} reps; se hicieron {performed_reps} reps"
    )
    if before is not None and abs(before[0] - performed_weight) > 0.01:
        assert abs(weight_after - before[0]) > 0.01, (
            f"El banner sigue mostrando el target viejo ({before[0]} kg) pese a la serie real"
        )
