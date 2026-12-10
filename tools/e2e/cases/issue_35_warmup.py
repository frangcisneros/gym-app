"""E2E de calentamientos (P0 2026-12-09).

1. Completar una serie de CALENTAMIENTO arranca el descanso y postea la
   notificacion del timer (antes solo pasaba con series efectivas).
2. Apagar "Anotar calentamientos" con la sesion abierta borra los calentamientos
   pendientes: al volver al entreno no queda ninguno.
"""

from __future__ import annotations

import time

from adb_e2e_verify import SELECTORS, reset_app

WARMUP_PILL = r"^calent\.$|^warmup$"
WARMUP_LABEL = r"calent\.|warmup"
LOG_WARMUP_TITLE = r"anotar\s+calentamientos|log\s+warm-?up"
PRE_WORKOUT_SKIP = r"omitir|skip"
CHANNEL_ONGOING = "rest_timer_v2"


def _now_set(driver) -> None:
    for _ in range(3):
        hierarchy = driver.dump_hierarchy()
        accept = hierarchy.find_nodes(r"^aceptar$|^accept$")
        if not accept:
            return
        driver.tap_node(hierarchy, accept[0])
        time.sleep(0.8)


def _settings_switch(driver):
    driver.scroll_to_find(LOG_WARMUP_TITLE, max_swipes=10)
    hierarchy = driver.dump_hierarchy()
    titles = hierarchy.find_nodes(LOG_WARMUP_TITLE)
    assert titles, "No se encontro el ajuste 'Anotar calentamientos'"
    title = titles[-1]
    tol = max(48, title.height)
    switches = [
        n
        for n in hierarchy.all_nodes
        if "switch" in n.clazz.lower() and abs(n.cy - title.cy) <= tol and n.width > 0
    ]
    if not switches:
        switches = [
            n
            for n in hierarchy.all_nodes
            if n.clickable and abs(n.cy - title.cy) <= tol and n.x1 >= int(hierarchy.screen_w * 0.6)
        ]
    assert switches, "No se encontro el Switch de 'Anotar calentamientos'"
    return hierarchy, max(switches, key=lambda n: n.area)


def flow_issue_35_warmup(driver) -> None:
    reset_app(driver)
    _now_set(driver)
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=20.0)
    driver.tap_text(SELECTORS["hero_start_cta"])
    if driver.dump_hierarchy().find_nodes(PRE_WORKOUT_SKIP):
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)

    # 1) Marcar la serie actual como calentamiento y completarla.
    driver.tap_text(WARMUP_PILL, scroll_if_needed=False)
    driver.wait_for(WARMUP_LABEL, timeout_s=6.0)
    hierarchy = driver.dump_hierarchy()
    completes = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
    assert completes, "Falta el boton Completar serie"
    driver.tap_node(hierarchy, completes[0])

    driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=6.0)
    out = driver.adb._run(["shell", "dumpsys", "notification", "--noredact"], check=False).stdout or ""
    assert ("channel=" + CHANNEL_ONGOING) in out, (
        "Issue P0: completar un calentamiento no posteo la notificacion de descanso"
    )
    driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
    time.sleep(0.5)

    # 2) Apagar el toggle con la sesion abierta: no deben quedar calentamientos.
    driver.press_back()
    time.sleep(0.8)
    driver.tap_text(SELECTORS["card_settings"], scroll_if_needed=True)
    hierarchy, switch = _settings_switch(driver)
    if switch.checked:
        driver.tap_node(hierarchy, switch)
        time.sleep(0.6)
    driver.press_back()
    time.sleep(0.8)
    hierarchy = driver.dump_hierarchy()
    resume = hierarchy.find_nodes(r"continuar|entreno\s+en\s+curso|entreno\s+libre")
    assert resume, "No se pudo volver a la sesion activa"
    driver.tap_node(hierarchy, max(resume, key=lambda n: n.area))
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=10.0)

    hierarchy = driver.dump_hierarchy()
    # Un calentamiento ya completado sigue en el historial y puede aparecer como
    # "Calent. 1" en la pill de serie anterior. Lo que no puede quedar es la serie
    # ACTUAL en calentamiento (la etiqueta central incluye "de N").
    left = hierarchy.find_nodes(r"calent\.\s*\d+\s+de\s+\d+")
    assert not left, (
        "Issue P0: con 'Anotar calentamientos' apagado la serie actual sigue siendo calentamiento: "
        + ", ".join((n.text or n.content_desc or "") for n in left)
    )

    # Restaurar la preferencia y descartar la sesion.
    driver.press_back()
    time.sleep(0.6)
    driver.tap_text(SELECTORS["card_settings"], scroll_if_needed=True)
    hierarchy, switch = _settings_switch(driver)
    if not switch.checked:
        driver.tap_node(hierarchy, switch)
        time.sleep(0.4)
    driver.press_back()
    time.sleep(0.6)
    hierarchy = driver.dump_hierarchy()
    resume = hierarchy.find_nodes(r"continuar|entreno\s+en\s+curso")
    if resume:
        driver.tap_node(hierarchy, max(resume, key=lambda n: n.area))
        time.sleep(0.6)
        hierarchy = driver.dump_hierarchy()
        discard = hierarchy.find_nodes(r"^descartar$")
        if discard:
            driver.tap_node(hierarchy, discard[0])
            time.sleep(0.6)
            confirm = driver.dump_hierarchy().find_nodes(r"^descartar$|^salir$|^si$|^sí$")
            if confirm:
                driver.tap_node(driver.dump_hierarchy(), confirm[-1])
