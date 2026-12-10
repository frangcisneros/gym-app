"""E2E del hueco del recuadro (reporte del 2026-12-09, issue #35).

La card de la serie activa se estiraba a todo el alto disponible con
Arrangement.spacedBy: en pantallas altas quedaban ~130 dp de aire muerto debajo
de PESO/REPS. El caso mide el borde de la card en el arbol de UI y exige que la
ultima fila de contenido termine pegada al borde (<= 14 dp de aire).

Tambien mide los DOS gaps externos: header -> card y card -> carrusel. Una card
centrada en su slot con alto intrinseco (el bug reportado) deja ~200-250 dp
arriba y abajo; el layout correcto deja ~20 dp arriba y ~14 dp abajo.
"""

from __future__ import annotations

import re

from adb_e2e_verify import SELECTORS, reset_app

PRE_WORKOUT_SKIP = r"omitir|skip"
ALT_ANCHOR = r"alternativa|alternative"
HEADER_ANCHOR = r"superserie|superset"

MAX_GAP_TOP_DP = 26.0
MAX_GAP_BOTTOM_DP = 20.0
MAX_GAP_INTERNAL_DP = 14.0
MIN_GAP_INTERNAL_DP = -6.0
HEADER_FALLBACK_DP = 4.0


def _settle(driver) -> None:
    reset_app(driver)
    for _ in range(3):
        hierarchy = driver.dump_hierarchy()
        accept = hierarchy.find_nodes(r"^aceptar$|^accept$")
        if not accept:
            break
        driver.tap_node(hierarchy, accept[0])


def _start_session(driver):
    hierarchy = driver.dump_hierarchy()
    if hierarchy.find_nodes(SELECTORS["complete_set_btn"]):
        return hierarchy
    driver.tap_text(SELECTORS["hero_start_cta"])
    if driver.dump_hierarchy().find_nodes(PRE_WORKOUT_SKIP):
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    # Una lectura por check: el dump que encuentra el boton se reusa para medir la card.
    hierarchy, _ = driver.wait_for_hierarchy(SELECTORS["complete_set_btn"], timeout_s=15.0)
    return hierarchy


def _density(driver, hierarchy) -> float:
    """Densidad real del dispositivo (px por dp), leida de wm; nunca hardcodeada."""
    out = driver.adb._run(["shell", "wm", "density"], check=False).stdout or ""
    matches = re.findall(r"(?:Physical|Override) density:\s*(\d+)", out)
    assert matches, f"No se pudo leer 'wm density' (salida: {out!r})"
    density = int(matches[-1]) / 160.0
    size_out = driver.adb._run(["shell", "wm", "size"], check=False).stdout or ""
    sizes = re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)", size_out)
    assert sizes, f"No se pudo leer 'wm size' (salida: {size_out!r})"
    width, height = (int(part) for part in sizes[-1])
    assert (width, height) == (hierarchy.screen_w, hierarchy.screen_h), (
        "El dump de UI no coincide con 'wm size': "
        f"dump={hierarchy.screen_w}x{hierarchy.screen_h} wm={width}x{height}"
    )
    return density


def _clickable_target(node):
    """El nodo clickable mas cercano: el propio (Compose Surface) o un ancestro."""
    cur = node
    while cur is not None:
        if cur.clickable:
            return cur
        cur = cur.parent
    return None


def _card_bounds(hierarchy):
    # Contenedor: el menor nodo sin texto/content-desc, con ancho >= 80% de pantalla
    # y alto > 15% de pantalla, que contiene el centro del boton "Alternativa".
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


def _header_bottom(hierarchy, card, density) -> tuple[int, str]:
    """Borde inferior del header: chip de Superserie. Fallback: texto y2 + 4 dp."""
    hits = [
        n
        for n in hierarchy.find_nodes(HEADER_ANCHOR)
        if n.y2 <= card.y1
    ]
    assert hits, "No se encontro el chip de Superserie en el header"
    node = max(hits, key=lambda n: n.y2)
    clickable = _clickable_target(node)
    if clickable is not None:
        return clickable.y2, "nodo clickable del chip"
    return int(round(node.y2 + HEADER_FALLBACK_DP * density)), "texto y2 + 4 dp"


def _carousel_top(hierarchy, card, density) -> tuple[int, str]:
    """Borde superior del carrusel, sin depender de un content-desc que puede faltar.

    El carrusel es un HorizontalScrollView a todo el ancho con cards de ~112 dp.
    Si el nodo scrollable no aparece en el dump, se usa la fila de cards clickeables.
    """
    scrollers = [
        n
        for n in hierarchy.all_nodes
        if n.scrollable and n.y1 >= card.y2 and n.width >= hierarchy.screen_w * 0.9
    ]
    if scrollers:
        return min(scrollers, key=lambda n: n.y1).y1, "scrollable horizontal"
    cards = [
        n
        for n in hierarchy.all_nodes
        if n.clickable
        and n.y1 >= card.y2
        and n.height >= hierarchy.screen_h * 0.03
        and hierarchy.screen_w * 0.06 <= n.width <= hierarchy.screen_w * 0.14
    ]
    if cards:
        return min(cards, key=lambda n: n.y1).y1, "fila de cards del carrusel"
    wide = [
        n
        for n in hierarchy.all_nodes
        if n.y1 >= card.y2 and n.width >= hierarchy.screen_w * 0.9 and n.height > 0
    ]
    assert wide, "No se encontro el carrusel debajo de la card"
    return min(wide, key=lambda n: n.y1).y1, "contenedor ancho debajo de la card"


def flow_issue_35_card(driver) -> None:
    _settle(driver)
    hierarchy = _start_session(driver)
    density = _density(driver, hierarchy)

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

    header_bottom, header_src = _header_bottom(hierarchy, card, density)
    carousel_top, carousel_src = _carousel_top(hierarchy, card, density)

    gap_top_dp = (card.y1 - header_bottom) / density
    gap_bottom_dp = (carousel_top - card.y2) / density
    gap_interno_dp = (card.y2 - last_bottom) / density

    print(
        f"[issue_35_card] gaps dp: top={gap_top_dp:.1f} bottom={gap_bottom_dp:.1f} "
        f"interno={gap_interno_dp:.1f} (card y1..y2={card.y1}..{card.y2}, "
        f"header_bottom={header_bottom} [{header_src}], "
        f"carousel_top={carousel_top} [{carousel_src}])"
    )

    assert -MIN_GAP_INTERNAL_DP <= gap_interno_dp <= MAX_GAP_INTERNAL_DP, (
        f"Issue #35 gap interno: {gap_interno_dp:.1f} dp entre el ultimo control y el borde "
        f"inferior de la card (card {card.bounds}, ultimo contenido hasta y={last_bottom}). "
        f"Rango esperado [{MIN_GAP_INTERNAL_DP}, {MAX_GAP_INTERNAL_DP}] dp."
    )
    assert gap_top_dp <= MAX_GAP_TOP_DP, (
        f"Issue #35 gap superior: {gap_top_dp:.1f} dp entre header y card "
        f"(header_bottom={header_bottom}, card y1={card.y1}, card {card.bounds}). "
        f"Maximo {MAX_GAP_TOP_DP} dp."
    )
    assert gap_bottom_dp <= MAX_GAP_BOTTOM_DP, (
        f"Issue #35 gap inferior: {gap_bottom_dp:.1f} dp entre card y carrusel "
        f"(card y2={card.y2}, carousel_top={carousel_top}, card {card.bounds}). "
        f"Maximo {MAX_GAP_BOTTOM_DP} dp."
    )
