# Feedback → GitHub Issues

```
App (Ajustes -> Feedback / Ejercicio propio)
  --POST + X-Feedback-Token--> Cloudflare Worker (gym-app-feedback)
                                   --POST--> GitHub Issues (frangcisneros/gym-app)
```

## Cómo funciona

- **Envío directo:** La app manda un `POST` JSON al Worker configurado en `gradle.properties` (`feedbackEndpoint`) con el header `X-Feedback-Token` (`feedbackToken` de `keystore.properties` o `FEEDBACK_TOKEN` en CI). No hay token de GitHub dentro del APK ni casilla de mail/IMAP/cron.
- **Cola offline:** Si el usuario está sin conexión o hay un error temporal del servidor (`408`/`429`/`5xx`/red), el reporte se guarda localmente en `SharedPreferences("feedback_queue")` y se puede reenviar o eliminar desde *Ajustes → Feedback*.
- **Diagnóstico (`UsageLogger`):** Respeta el nivel elegido (`Full` / `Media` / `Sin mandar`). Cuando se adjunta, el Worker lo incluye dentro de un bloque `<details>` colapsable en el cuerpo del issue.

## Despliegue del Worker

Consultá [feedback-worker/README.md](../feedback-worker/README.md) para desplegar o actualizar el Worker y sus secrets (`GITHUB_TOKEN` y `APP_FEEDBACK_TOKEN`).
