# Feedback, agente diario y releases

```
App (Ajustes -> Feedback) --POST--> Web3Forms --mail--> gymappfeedback@gmail.com
                                                              |
                        agente de OpenCode (diario + disparo del dueño) lee por IMAP
                                                              |
                     tests + build + publish.ps1 --> GitHub Release --> Obtainium actualiza
```

## Casilla y envío

- Casilla: **gymappfeedback@gmail.com**, leída por IMAP con una app password.
- Envío: POST a `https://api.web3forms.com/submit` con la key pública de `gradle.properties` (`feedbackKey`) y el código de dueño si está cargado.
- Credenciales locales en `tools/feedback/.env` (ignorado por git): `EMAIL`, `APP_PASSWORD`, `OWNER_TOKEN`, `TOTP_SECRET`.
- La cuenta tiene verificación en dos pasos con Authenticator. La clave manual del authenticator es la de `TOTP_SECRET`; copiala también a tu teléfono para no depender de la PC.

## Qué manda la app

Mensaje, tipo (bug/idea/otro), contacto opcional, versión de la app, modelo de teléfono, Android e idioma. Nada de entrenamientos.

## Dueño vs. público

Es una sola APK. En Ajustes → **Modo dueño** se pega una vez el código secreto (`ownerToken` de `keystore.properties`). Con el código cargado aparecen el panel **Features pedidas** y el feedback viaja marcado como del dueño.

Disparo automático: si el mail trae el código de dueño (un bug, una idea mía o una orden del panel), el agente arranca en menos de 2 minutos. Los bugs se arreglan y se publican; las ideas mías entran a la cola como `pending` y no se desarrollan hasta que las marco desde el panel, así puedo juntar varias y que salgan en una sola versión. El feedback público se procesa en la corrida diaria.

## Corrida diaria (09:00, America/Argentina/Buenos_Aires)

1. `python tools\feedback\fetch_feedback.py` y leer el JSON nuevo.
2. Bugs públicos y del dueño: arreglar la causa raíz.
3. Ideas públicas y del dueño: agregarlas a `feedback/features.json` (status `pending`, `from` `anon` u `owner`). No se desarrollan ni se publica versión por ellas: el dueño las marca en el panel y salen juntas.
4. Órdenes `owner-develop`: implementar esos ids y marcarlos `done`. `owner-discard`: marcarlos `discarded`.
5. `.gradlew.bat :app:testProdDebugUnitTest`. Si falla, revertir ese cambio y seguir con el resto.
6. Si hubo bugs u órdenes implementadas, subir el patch de `version.txt`, commitear y `tools\release\publish.ps1`. Si la corrida sólo sumó ideas a la cola, alcanza con commitear y pushear `feedback/features.json`, sin tocar la versión ni publicar. El script corta si hay tests rojos o el árbol sucio.
7. Responder qué se publicó, qué quedó pendiente y por qué.

Reglas: nada de datos personales en el repo, no tocar `applicationId` ni el keystore, no borrar tablas ni migraciones, y si un pedido puede romper datos existentes se contesta y no se implementa.

## Panel "Features pedidas" (sólo owner)

Lee `feedback/features.json` desde `raw.githubusercontent.com`. Marcá una o varias y **Desarrollar** manda una orden por mail; **Descartar** manda el descarte. El agente la levanta en la próxima pasada del disparador.

## Publicar

```powershell
.\tools\release\publish.ps1 -Notes "Arregla el timer de descanso"
```

`versionName` sale de `version.txt`; `versionCode` se calcula de ahí (0.2.1 -> 201), así Obtainium siempre ve un número mayor. La build publicada es `prodRelease`.

## Instalar y actualizar

1. [Obtainium](https://github.com/ImranR98/Obtainium) → Add App → `https://github.com/frangcisneros/gym-app`.
2. La primera vez hay que desinstalar la debug (firma distinta). Antes: Ajustes → Backup → Exportar; después de instalar: Importar.

La firma vive en `app\keystore\gymapp-release.jks` + `keystore.properties`, ambos ignorados por git. **Backupealos**: sin esa clave no se pueden publicar actualizaciones que instalen encima.
