# Reglas de trabajo — GymApp

## Flujo de verificación y release
- **Testing:** No testear en el celular físico. Testear siempre con unit tests (`.\gradlew.bat :app:testProdDebugUnitTest`) y **de punta a punta en el emulador** (ver `docs/EMULADOR.md`), inventando o cargando datos en el emulador si hace falta para cubrir todos los flujos (incluidos gráficos e historial).
- **Entrega:** Una vez que esté todo OK, hacer `git commit`, `git push` y publicar la update (`.\tools\release\publish.ps1`, actualizando `version.txt` si corresponde; ver `docs/FEEDBACK.md`) para que llegue por Obtainium.
