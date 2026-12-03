# Reglas de trabajo — GymApp

## Flujo de verificación y release
- **Testing:** No testear en el celular físico. Testear siempre con unit tests (`.\gradlew.bat :app:testProdDebugUnitTest`) y en el **emulador** (ver `docs/EMULADOR.md`).
- **Entrega:** Una vez que esté todo OK, hacer `git commit`, `git push` y publicar la update (`.\tools\release\publish.ps1`, actualizando `version.txt` si corresponde; ver `docs/FEEDBACK.md`) para que llegue por Obtainium.
