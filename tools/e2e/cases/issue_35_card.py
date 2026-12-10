"""E2E del hueco del recuadro (reporte del 2026-12-09, issue #35).

La card de la serie activa se estiraba a todo el alto disponible con
Arrangement.spacedBy: en pantallas altas quedaban ~130 dp de aire muerto debajo
de PESO/REPS. El caso mide el borde de la card en el arbol de UI y exige que la
ultima fila de contenido termine pegada al borde (<= 8 dp de aire).
"""

from __future__ import annotations

from adb_e2e_verify import SELECTORS, reset_app

PRE_WORKOUT_SKIP = r"omitir|skip"
ALT_ANCHOR = r"alternativa|alternative"
MAX_GAP_DP = 8.0


def _settle(driver) -> None:
    reset_app(driver)
    for _ in range(3):
        hierarchy = driver.dump_hierarchy()
        accept = hierarchy.find_nodes(r"^aceptar$|^accept$")
        if not accept:
            break
        driver.tap_node(hierarchy, accept[0])


def _start_session(driver) -> None:
    hierarchy = driver.dump_hierarchy()
    if hierarchy.find_nodes(SELECTORS["complete_set_btn"]):
        return
    driver.tap_text(SELECTORS["hero_start_cta"])
    if driver.dump_hierarchy().find_nodes(PRE_WORKOUT_SKIP):
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)


def _card_bounds(hierarchy):
    alt = hierarchy.find_nodes(ALT_ANCHOR, match_attr="content-desc")
    assert alt, "No se encontro el boton Alternativa de la card activa"
    anchor = alt[0]
    candidates = [
        n
        for n in hierarchy.all_nodes
        if not n.clickable
        and not (n.text or "").strip()
        and not (n.content_desc or "").strip()
        and n.width >= hierarchy.screen_w * 0.8
        and n.height > hierarchy.screen_h * 0.15
        and n.x1 <= anchor.cx <= n.x2
        and n.y1 <= anchor.cy <= n.y2
    ]
    assert candidates, "No se encontro el contenedor de la card activa"
    return min(candidates, key=lambda n: n.area)


def flow_issue_35_card(driver) -> None:
    _settle(driver)
    _start_session(driver)

    hierarchy = driver.dump_hierarchy()
    card = _card_bounds(hierarchy)
    inside = [
        n
        for n in hierarchy.all_nodes
        if n is not card
        and n.bounds != card.bounds
        and card.x1 <= n.cx <= card.x2
        and card.y1 <= n.cy <= card.y2
        and ((n.text or "").strip() or (n.content_desc or "").strip())
    ]
    assert inside, "La card activa no tiene contenido en el arbol de UI"
    last_bottom = max(n.y2 for n in inside)
    density = hierarchy.screen_h / (2400 / 2.625) if hierarchy.screen_h != 2400 else 2.625
    gap_dp = (card.y2 - last_bottom) / density
    assert -6.0 <= gap_dp <= MAX_GAP_DP, (
        f"Issue #35: la card deja {gap_dp:.1f} dp de aire debajo del ultimo control "
        f"(card {card.bounds}, ultimo contenido hasta y={last_bottom}). Maximo {MAX_GAP_DP} dp."
    )
