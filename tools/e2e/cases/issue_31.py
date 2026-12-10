"""E2E case for issue #31: en el constructor de rutinas el diálogo de ejercicio propio
debe mostrar el checkbox "Enviar como idea" y disparar el envío al confirmar.

Requiere una build con feedbackKey configurada: el checkbox solo se pinta si
BuildConfig.FEEDBACK_KEY no está vacío.

Nota: el harness E2E no tiene backend mock; tras confirmar se ejecuta el envío real
a Web3Forms. No se puede observar el request desde el driver, así que el caso
verifica lo visible: checkbox presente, marcable, y el confirmar cierra el diálogo
sin perder la creación del ejercicio.
"""

from __future__ import annotations

import time

from adb_e2e_verify import SELECTORS, reset_app

CREATE_EXERCISE_LINK = r"\+\s*crear\s+ejercicio|create\s+exercise"
CREATE_DIALOG_TITLE = r"ejercicio\s+personalizado|custom\s+exercise"
IDEA_CHECKBOX = r"enviar\s+como\s+idea|send\s+as\s+idea"
ADD_BUTTON = r"^agregar$|^add$"
CUSTOM_NAME = "E2E Idea 31"


def _idea_checkbox(hierarchy, label):
    """Control marcable del checkbox "Enviar como idea", no el texto de la etiqueta.

    La etiqueta es un Text no clickable; tocar su centro no marca nada. Se busca el
    nodo clickable/con estado a la izquierda del texto en la misma fila.
    """
    if label.clickable or label.checked:
        return label
    tol = max(64, label.height * 2)
    stateful = [
        n
        for n in hierarchy.all_nodes
        if abs(n.cy - label.cy) <= tol
        and (n.checked or "check" in n.clazz.lower())
    ]
    if stateful:
        return max(stateful, key=lambda n: n.area)
    left = [
        n
        for n in hierarchy.all_nodes
        if n.clickable
        and n.area > 0
        and abs(n.cy - label.cy) <= tol
        and n.x1 < label.x1
        and n.x2 <= label.x1 + 8
    ]
    return max(left, key=lambda n: n.area) if left else None


def _idea_is_checked(hierarchy, label) -> bool:
    tol = max(64, label.height * 2)
    return any(
        n.checked for n in hierarchy.all_nodes if abs(n.cy - label.cy) <= tol
    )


def _go_home(driver) -> None:
    for _ in range(5):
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


def flow_issue_31(driver) -> None:
    """Abre el builder, crea un ejercicio propio y verifica el check de idea."""
    reset_app(driver)
    _go_home(driver)
    driver.tap_text(SELECTORS["card_routine_builder"])
    # El builder puede retomar un borrador en el paso 2/3 y no mostrar el nombre.
    try:
        driver.wait_for(SELECTORS["routine_name_field"], timeout_s=4.0)
    except AssertionError:
        # Opcional: el builder puede retomar un borrador en el paso 2/3, donde el campo de
        # nombre no existe. El caso sólo necesita llegar a "+ Crear ejercicio".
        pass

    # Elegir un músculo activo para que aparezca el acceso "+ Crear ejercicio".
    if driver.dump_hierarchy().find_nodes(SELECTORS["chip_chest"]):
        driver.tap_text(SELECTORS["chip_chest"], scroll_if_needed=False)
    driver.tap_text(CREATE_EXERCISE_LINK)
    driver.wait_for(CREATE_DIALOG_TITLE)

    hierarchy = driver.dump_hierarchy()
    editables = [node for node in hierarchy.all_nodes if node.editable]
    assert editables, "El diálogo de ejercicio personalizado no tiene campos editables"
    driver.enter_text(editables[0], CUSTOM_NAME)

    hierarchy = driver.dump_hierarchy()
    idea_nodes = hierarchy.find_nodes(IDEA_CHECKBOX)
    assert idea_nodes, (
        "El diálogo abierto desde el builder no muestra el checkbox 'Enviar como idea' "
        "(issue #31)"
    )

    # Marcar la idea y confirmar. Tocar el texto no marca el Checkbox: hay que tocar el control.
    label = idea_nodes[0]
    checkbox = _idea_checkbox(hierarchy, label)
    assert checkbox is not None, (
        "El checkbox 'Enviar como idea' no expone un control marcable junto a su etiqueta"
    )
    driver.tap_node(hierarchy, checkbox)
    hierarchy = driver.dump_hierarchy()
    assert _idea_is_checked(hierarchy, label), (
        "El checkbox 'Enviar como idea' no quedó marcado al tocarlo (issue #31); "
        "confirmar así no dispara el envío de la idea"
    )
    driver.tap_text(ADD_BUTTON, scroll_if_needed=False)

    # El diálogo se cierra y el ejercicio se crea; el envío de la idea corre en background.
    after = driver.dump_hierarchy()
    deadline = time.monotonic() + 8.0
    while time.monotonic() < deadline and after.find_nodes(CREATE_DIALOG_TITLE):
        time.sleep(0.3)
        after = driver.dump_hierarchy()
    assert not after.find_nodes(CREATE_DIALOG_TITLE), (
        "El diálogo siguió abierto después de confirmar con la idea marcada"
    )
