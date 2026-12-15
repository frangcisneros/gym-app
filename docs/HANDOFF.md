# HANDOFF — estado al 2026-12-15

## Publicado
- **0.3.11** (tag `v0.3.11`, commit `f13e0ae`): asset `GymApp.apk` 4.155.086 B, SHA256 `a18ec88afe48113911577d0fe8b5a4e1299034af903c5dc4bc3afbb1ff86040f`, versionCode 311.
  - Feedback directo vía Cloudflare Worker → GitHub Issues (`feedback-worker/`, `FeedbackSender.kt`, `FeedbackDialog.kt`).
  - Adjuntar y anotar capturas en feedback (#74): selector de pantalla genérica para bugs + imagen propia + editor de zona/trazo (`FeedbackAttachmentEditor.kt`) + Worker desplegado en producción con KV `FEEDBACK_IMAGES` (`23dfea76965f421c99076a24ad9efbc0`) y `GET /image/:key` verificado E2E.
  - Alarma de fin de descanso en pantalla bloqueada y desbloqueada (#70): `setAlarmClock` + `rest_finished_v2` con `USAGE_ALARM`, vibración y fallback de tono cuando falta `POST_NOTIFICATIONS`.
  - Progresión tras series fallidas o bajas en reps (#71): ajuste hacia abajo por reps típicas históricas, caída intrasesión y RIR.
  - Animación dedicada `cable_lateral_raise.gif` (#72).
  - Conteo/estado verde de ejercicios completos y números de serie monótonos (#73), y hints separados `ant.` para peso y reps (#75).
  - Gate E2E completo verde (#58): `tools/release/gate.sh full` 12/12 tests OK en 556 s.
- Link permanente Obtainium: `https://github.com/frangcisneros/gym-app/releases/latest/download/GymApp.apk` → `v0.3.11` (302 → 200).

## Anterior: 0.3.10
- **0.3.10** (tag `v0.3.10`, commit `5bbbf81`): asset `GymApp.apk` 3.965.584 B, SHA256 `513837ad…6d2e15fb`, versionCode 310.
- Entró: card de sesión con reparto dinámico por filas (piso 48 dp, sobrante a filas, válido a 1.0x/1.3x/1.5x); header legible (stats en un nodo, iconos y botones completos); nombres de ejercicio completos en card y carrusel; `CardRowPlanTest` (7), helpers de legibilidad/huecos y `LayoutAuditTest`.

## Gate completo medido con el flujo nuevo
- **603 s** (12 tests, 2 fallas): `Issue3032` e `Issue33`. Antes: 693–817 s.
- El intento de reset por fixture y caché de nodos **empeoró** la suite (1181 s, 5 fallas) y fue revertido.
- `LayoutAuditTest` queda ignorado hasta calibrar secciones y umbrales.

## Gate posterior a publicar: rojo (issue #58)
- `Issue285b`: el hook de debug deja el onboarding en inglés.
- `Issue3032`: intermitente ("No hay serie incompleta").
- `Issue33`: process crashed.
- No bloquearon la entrega: publish fue acotado (unit + release) y la suite corrió después.

## Flujo nuevo (esto es lo importante)
- `tools/release/gate.ps1 -Stage fast|case|full`:
  - `fast`: unitarios + APKs debug/e2e, **9–21 s** medidos.
  - `case -Cases <regex>`: instala y corre sólo esos casos, **16 s** medidos con `Issue35CardTest`.
  - `full`: suite completa, sólo antes de publicar.
- `tools/release/cases-map.json`: mapa path → caso, usado con `git diff --name-only`.
- Contadores de tests y mutaciones **derivados del código**, no escritos a mano (un 12 vs 13 hacía fallar el gate después de 13 min).
- `tools/release/gate-runs.log`: una línea por corrida (stage, casos, wall, verde/rojo).
- E2E: reset por fixture de DB, caché de nodos por paso, una sola copia de DB por muestra. **Sin verificar con la suite completa todavía** (pendiente).
- `gradle.properties`: build cache, parallel, configure-on-demand, vfs watch, heap 4 GB.
- Este proyecto desactiva los MCP `browse` y `hex` (`opencode.json`): 31 herramientas menos por request.

## Trampa conocida (nueva)
- El daemon de Gradle **hereda el stdout**: si redirigís la salida de `gate.ps1` con un pipe (`| Select-Object`), el comando queda colgado aunque el gate ya terminó. Redirigí a archivo (`*> file`) y leé el archivo.

## Próximo (0.3.11)
1. Los tres rojos del gate posterior (#58).
2. Correr la suite completa una vez con el reset por fixture y comparar wall (antes 693–817 s).
3. Calibrar `LayoutAuditTest` y los umbrales de huecos.
4. Legibilidad en builder, ejercicios y gráficos (el resto de las pantallas).
5. Mutaciones 9–13 en device.

## Reglas nuevas (globales, en `~/.config/opencode/AGENTS.md`)
- Escalera de verificación: unitarios → build → caso → suite completa sólo pre-publicación.
- Sesión corta (≤60 turnos / 80k tokens) con handoff escrito.
- Un emulador a la vez; `gradlew --stop` al terminar.
- Umbral de delegación: 1 archivo → main, 2–3 → worker, 4+ → orquestador.
