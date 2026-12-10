"""E2E del déficit fantasma de #19 (2026-12-09).

Corre al final del suite: resetea la app y no debe borrar el historial que usan otros casos.

Bug: AdaptiveScheduler planificaba los slots de la semana anteriores al inicio del
tracking. Un usuario nuevo (tracking empieza hoy) veía "faltan N sesión(es)" e
"Imposible completar la semana ... déficit de M" en Home aunque recién arrancaba.

Chequeo negativo: con reset limpio + onboarding, Home muestra el hero y NO muestra
el aviso de sesiones faltantes, ni "Imposible completar la semana", ni "déficit".
"""

from __future__ import annotations

import time

from adb_e2e_verify import SELECTORS, reset_app

FORBIDDEN = (
    r"faltan\s+\d+\s+sesi[oó]n",
    r"imposible\s+completar\s+la\s+semana",
    r"d[eé]ficit",
    r"\d+\s+session\(es\)\s+pending",
    r"atrasad[ao]s?|(sesi[oó]n|sesiones)\s+pendiente",
    r"impossible\s+to\s+finish\s+this\s+week",
    r"deficit",
)
# Textos del resumen del scheduler: esperar uno evita un PASS por pantalla aún vacía.
SUMMARY_READY = (
    r"al\s+d[ií]a|on\s+track",
    r"recuperable|recoverable",
    r"sin\s+descanso|rest\s+day",
    r"gym\s+cerrado|gym\s+closed",
    r"sin\s+d[ií]as|no\s+open\s+days",
    r"d[ií]a\s+de\s+descanso\s+programado|sin\s+sesiones\s+atrasadas",
)


def flow_issue_home_19(driver) -> None:
    # Reset limpio + onboarding ES + telemetría: tracking empieza hoy.
    reset_app(driver)
    driver.wait_for(SELECTORS["hero_today_routine"], timeout_s=25.0)

    hierarchy = driver.dump_hierarchy()
    assert hierarchy.find_nodes(SELECTORS["hero_today_routine"]), (
        "Issue #19: falta el hero 'Rutina de Hoy' en Home tras el onboarding"
    )

    # Esperar a que el scheduler pinte su resumen (DB asíncrona) antes de leer.
    deadline = time.monotonic() + 15.0
    while not hierarchy.find_nodes("|".join(SUMMARY_READY)):
        assert time.monotonic() < deadline, (
            "Issue #19: el resumen adaptativo no apareció en Home; no se puede validar el déficit"
        )
        time.sleep(0.5)
        hierarchy = driver.dump_hierarchy()

    hits = []
    for pattern in FORBIDDEN:
        hits.extend(hierarchy.find_nodes(pattern))
    assert not hits, (
        "Issue #19: usuario nuevo con tracking desde hoy no debe ver déficit/sesiones faltantes: "
        + ", ".join((n.text or n.content_desc or "") for n in hits)
    )

    # El hero debe ofrecer una acción (empezar o entreno libre), no una pantalla vacía.
    hero_actions = hierarchy.find_nodes(SELECTORS["hero_start_cta"])
    assert hero_actions, "Issue #19: el hero no muestra CTA de inicio/entreno libre"
