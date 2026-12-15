# Worker de Feedback → GitHub Issues (`gym-app-feedback`)

Proxy serverless gratuito en **Cloudflare Workers** para **GymApp**. Recibe reportes desde la app (incluidos logs opcionales de `UsageLogger` en un bloque colapsable) y crea el Issue directamente en `frangcisneros/gym-app`.

## Despliegue y secrets

```bash
cd feedback-worker
npm test
npx wrangler deploy
npx wrangler secret put GITHUB_TOKEN
npx wrangler secret put APP_FEEDBACK_TOKEN
```

- `GITHUB_TOKEN`: Fine-Grained PAT limitado únicamente a `frangcisneros/gym-app` con permiso **Issues: Read and write**.
- `APP_FEEDBACK_TOKEN`: secreto compartido validado mediante `X-Feedback-Token`.
- `FEEDBACK_IMAGES` (opcional, KV namespace): almacena capturas adjuntas (`POST /feedback` → `GET /image/:key`) para embeberlas como `![Captura adjunta](...)` en el Issue. Crear con `npx wrangler kv namespace create FEEDBACK_IMAGES`, agregar el `id` en `wrangler.toml` y correr `npx wrangler deploy`.

## Configuración en el build de Android

- `gradle.properties`: `feedbackEndpoint=https://gym-app-feedback.<subdominio>.workers.dev/feedback`
- `keystore.properties` (ignorado por git): `feedbackToken=<APP_FEEDBACK_TOKEN>`
- GitHub Actions Secrets (si se compila en CI): `FEEDBACK_ENDPOINT` y `FEEDBACK_TOKEN`.
