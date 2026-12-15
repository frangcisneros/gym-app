# Reglas de trabajo — GymApp

## Flujo de verificación y release
- **Testing:** No testear en el celular físico. La suite principal es la de UI JVM (Robolectric + Compose UI Test + Room in-memory) en `app/src/test/java/com/gymapp/ui/e2e/`: `bash tools/release/gate.sh jvm` (sin emulador). Todo lo que se pueda probar así se prueba así; `:e2e` queda como suite legacy de device (pantalla bloqueada/OEM, IME real, capturas) y se corre sólo cuando el caso lo requiere (ver `docs/OPERACION.md` y `docs/EMULADOR.md`).
- **Entrega:** Una vez que esté todo OK, hacer `git commit`, `git push` y publicar la update (`.\tools\release\publish.ps1`, actualizando `version.txt` si corresponde; ver `docs/FEEDBACK.md`) para que llegue por Obtainium.
