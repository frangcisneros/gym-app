# Casos E2E por issue

Paquete de casos de regresión que se ejecutan **después** de los flows base de
`tools/e2e/adb_e2e_verify.py` con el flag `--cases`.

## Interfaz

Cada archivo se llama `issueNN.py` y expone exactamente una función:

```python
def flow_issueNN(driver) -> None:
    ...
```

El nombre de la función debe ser `flow_` + el nombre del archivo sin `.py`.
Por ejemplo, `issue42.py` expone `flow_issue42(driver)`.

`driver` es un `UiDriver` ya conectado al dispositivo. Un caso puede usar:

| Método | Uso |
| :--- | :--- |
| `driver.dump_hierarchy()` | Devuelve `UiHierarchy`; buscá nodos con `find_nodes(patrón)`. |
| `driver.tap_text(patrón, ...)` | Busca por texto/content-desc, hace swipe si hace falta y toca. |
| `driver.tap_node(hierarchy, node)` | Toca un nodo ya resuelto. |
| `driver.enter_text(node, "texto")` | Enfoca, limpia y escribe en un editable. |
| `driver.wait_for(patrón, timeout_s=...)` | Espera a que aparezca el patrón. |
| `driver.press_back()` | Envía KEYCODE_BACK. |
| `driver.scroll_to_find(patrón, max_swipes=...)` | Swipea hasta encontrar el patrón. |

Los selectores compartidos viven en `SELECTORS` dentro de `adb_e2e_verify.py`;
un caso puede importarlos con:

```python
from adb_e2e_verify import SELECTORS
```

## Cómo correrlos

```powershell
python tools/e2e/adb_e2e_verify.py --flow workout --cases
```

Si `cases/` no tiene archivos `issue*.py`, el flag `--cases` no falla: informa
`[CASES] No issueNN.py cases found` y termina normal.

## Reglas

- Un archivo por issue.
- Sin dependencias externas: solo stdlib y `UiDriver`.
- Un caso falla con `AssertionError`; no maneja reintentos propios.
- No cambiar estado global ni preferencias del dispositivo sin restaurarlo.
