"""E2E case for issues #30/#32: la sugerencia debe reflejar la serie hecha en la sesión actual.

Se descubre automáticamente con `python tools/e2e/adb_e2e_verify.py --cases`.
"""

from __future__ import annotations

import re

from adb_e2e_verify import SELECTORS, reset_app

BANNER_SELECTOR = r"sugerencia:|suggested:"


def _ensure_session(driver) -> None:
    h = driver.dump_hierarchy()
    if not h.find_nodes(SELECTORS["complete_set_btn"]):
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


def flow_issue_30_32(driver) -> None:
    """Hace una serie desviada y verifica que el banner no repita el target viejo.

    Requiere estar dentro de una sesión activa con el ejercicio enfocado.
    """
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
