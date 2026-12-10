"""E2E de calentamientos (P0 2026-12-09).

1. Completar una serie de CALENTAMIENTO arranca el descanso y postea la
   notificacion del timer (antes solo pasaba con series efectivas).
2. Apagar "Anotar calentamientos" con la sesion abierta borra los calentamientos
   pendientes: al volver al entreno no queda ninguno.
"""

from __future__ import annotations

import re
import time

from adb_e2e_verify import PACKAGE_ID, SELECTORS, reset_app

WARMUP_PILL = r"^calent\.$|^warmup$"
# Etiqueta central de la serie enfocada (incluye "de N"); las pills de navegación no.
POS_WARMUP = r"^calent\.\s*\d+\s+de\s+\d+$|^warmup\s+\d+\s+of\s+\d+$"
POS_WORKING = r"^serie\s+\d+\s+de\s+\d+$|^set\s+\d+\s+of\s+\d+$"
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


def _card_inputs(driver):
    hierarchy = driver.dump_hierarchy()
    completes = hierarchy.find_nodes(SELECTORS["complete_set_btn"])
    assert completes, "Falta el boton Completar serie"
    inputs = hierarchy.find_card_inputs(completes[0])
    assert len(inputs) >= 2, f"Se esperaban inputs de peso/reps, hay {len(inputs)}"
    return hierarchy, inputs


def _numeric_ghosts(hierarchy, field) -> list[str]:
    """content-desc numéricos dentro del área del input (fantasma del plan).

    Según cómo Compose una semantics, el content-desc cae en el EditText o en un View
    hermano superpuesto; se aceptan ambos para no depender de ese detalle.
    """
    return [
        (n.content_desc or "").strip()
        for n in hierarchy.all_nodes
        if re.fullmatch(r"\d+(?:[.,]\d+)?", (n.content_desc or "").strip())
        and field.x1 <= n.cx <= field.x2
        and field.y1 <= n.cy <= field.y2
    ]


def _rest_notification_posted(out: str) -> bool:
    """True si el descanso EN CURSO posteó su notificación (canal + título "Descanso").

    No alcanza con ver "channel=rest_timer_v2" en cualquier línea: el dumpsys también
    lista definiciones de canal y avisos previos. Se exige un NotificationRecord de la
    app con ese canal y el título de descanso, que show() sólo usa con isResting.
    """
    for block in re.split(r"NotificationRecord\(", out):
        if PACKAGE_ID not in block or CHANNEL_ONGOING not in block:
            continue
        if re.search(r"android\.title=.*(descanso|\brest\b)", block, re.IGNORECASE):
            return True
    return False


def _current_is_warmup(driver) -> bool:
    # El content-desc del toggle refleja el MODO global, no el tipo de la serie actual.
    # El tipo real está en la etiqueta central "Calent. N de M" / "Serie N de M".
    return bool(driver.dump_hierarchy().find_nodes(POS_WARMUP))


def _focus_other_set_then_back(driver) -> None:
    hierarchy = driver.dump_hierarchy()
    nexts = hierarchy.find_nodes(r"serie\s+siguiente|next\s+set", match_attr="content-desc")
    assert nexts, "No hay flecha 'Serie siguiente' para recomponer la card"
    driver.tap_node(hierarchy, nexts[0])
    driver.wait_for(POS_WORKING, timeout_s=6.0)
    hierarchy = driver.dump_hierarchy()
    prevs = hierarchy.find_nodes(r"serie\s+anterior|previous\s+set", match_attr="content-desc")
    assert prevs, "No hay flecha 'Serie anterior' para volver al calentamiento"
    driver.tap_node(hierarchy, prevs[0])
    driver.wait_for(POS_WARMUP, timeout_s=6.0)


def flow_issue_35_warmup(driver) -> None:
    reset_app(driver)
    _now_set(driver)
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=20.0)
    driver.tap_text(SELECTORS["hero_start_cta"])
    if driver.dump_hierarchy().find_nodes(PRE_WORKOUT_SKIP):
        driver.tap_text(PRE_WORKOUT_SKIP, scroll_if_needed=False)
    driver.wait_for(SELECTORS["complete_set_btn"], timeout_s=15.0)

    # 1) La serie actual debe ser calentamiento (la rutina sembrada trae una).
    if not _current_is_warmup(driver):
        driver.tap_text(WARMUP_PILL, scroll_if_needed=False)
    driver.wait_for(POS_WARMUP, timeout_s=6.0)

    # Guardar un plan real en la serie (los inputs persisten al tipear) y recomponer la
    # card: así el estado inicial vuelve a leer la serie con peso/reps > 0. El bug era
    # precargar ese PLAN como texto real; el fantasma debe vivir sólo en content-desc.
    hierarchy, inputs = _card_inputs(driver)
    driver.enter_text(inputs[0], "40")
    hierarchy, inputs = _card_inputs(driver)
    driver.enter_text(inputs[1], "10")
    _focus_other_set_then_back(driver)

    hierarchy, inputs = _card_inputs(driver)
    weight_input, reps_input = inputs[0], inputs[1]
    weight_text = (weight_input.text or "").strip()
    reps_text = (reps_input.text or "").strip()
    assert weight_text == "", (
        "Issue #35: el calentamiento debe abrir con el campo de PESO vacío, "
        f"pero trae texto real precargado: {weight_text!r}"
    )
    assert reps_text == "", (
        f"Issue #35: el campo de REPS del calentamiento debe estar vacío, trae {reps_text!r}"
    )
    weight_ghosts = _numeric_ghosts(hierarchy, weight_input)
    assert "40" in weight_ghosts, (
        "Issue #35: el fantasma del PESO debe exponer el plan (40) como content-desc numérico, "
        f"visto={weight_ghosts!r}. Sin esto el caso no distingue fantasma de prefill."
    )
    reps_ghosts = _numeric_ghosts(hierarchy, reps_input)
    assert "10" in reps_ghosts, (
        "Issue #35: el fantasma de REPS debe exponer el plan (10) como content-desc numérico, "
        f"visto={reps_ghosts!r}"
    )

    # Completar el calentamiento: debe arrancar descanso y postear la notificación.
    hierarchy, _ = _card_inputs(driver)
    driver.tap_node(hierarchy, hierarchy.find_nodes(SELECTORS["complete_set_btn"])[0])

    # skip_rest_btn confirma que el descanso arrancó en pantalla; el dump confirma el aviso.
    driver.wait_for(SELECTORS["skip_rest_btn"], timeout_s=6.0)
    out = driver.adb._run(["shell", "dumpsys", "notification", "--noredact"], check=False).stdout or ""
    assert _rest_notification_posted(out), (
        "Issue P0: completar un calentamiento no posteo la notificacion del descanso "
        f"(faltó canal {CHANNEL_ONGOING} con título de descanso en un NotificationRecord de {PACKAGE_ID})"
    )
    driver.tap_text(SELECTORS["skip_rest_btn"], scroll_if_needed=False)
    time.sleep(0.5)

    # La serie enfocada tras el descanso debe ser una efectiva pendiente. Si el foco quedó
    # en el calentamiento completado, avanzar para no desmarcarlo.
    # El modo calentamiento global quedó prendido al marcar la primera serie. Apagarlo
    # con el toggle devuelve la serie enfocada (que el modo marcó) a efectiva.
    hierarchy = driver.dump_hierarchy()
    mode_off = hierarchy.find_nodes(SELECTORS["set_type_warmup_off"])
    if mode_off:
        driver.tap_node(hierarchy, mode_off[0])
        time.sleep(0.6)

    for _ in range(4):
        if driver.dump_hierarchy().find_nodes(POS_WORKING):
            break
        hierarchy = driver.dump_hierarchy()
        nexts = hierarchy.find_nodes(r"serie\s+siguiente|next\s+set", match_attr="content-desc")
        assert nexts, "No se pudo avanzar a una serie efectiva pendiente"
        driver.tap_node(hierarchy, nexts[0])
        time.sleep(0.6)
    assert driver.dump_hierarchy().find_nodes(POS_WORKING), (
        "Tras el descanso no se encontró una serie efectiva pendiente"
    )

    # Marcar la serie efectiva actual como calentamiento PENDIENTE: es la que el toggle
    # apagado debe borrar. Sin esto el chequeo de abajo pasaría por no haber nada que borrar.
    driver.tap_text(WARMUP_PILL, scroll_if_needed=False)
    driver.wait_for(POS_WARMUP, timeout_s=6.0)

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
    left = hierarchy.find_nodes(POS_WARMUP)
    assert not left, (
        "Issue P0: con 'Anotar calentamientos' apagado la serie actual sigue siendo calentamiento: "
        + ", ".join((n.text or n.content_desc or "") for n in left)
    )
    assert hierarchy.find_nodes(POS_WORKING), (
        "Issue P0: tras apagar 'Anotar calentamientos' la serie actual debería volver a efectiva"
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
