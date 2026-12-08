# panorama-000

Pruebas de **PanOrama** (app de widgets personalizables y compartidos para Android).

## Instalar en Android (para pruebas)

1. Descarga el APK desde [`apk/PanOrama-debug.apk`](./apk/PanOrama-debug.apk) (en GitHub abre el archivo y toca **Download raw** / **Descargar**).
2. En tu teléfono Android, abre el archivo `.apk` descargado y acepta instalar desde orígenes desconocidos si te lo pide.
3. Abre **PanOrama**, ve a la pestaña **Amigos** e inicia sesión con **Google**.
4. Comparte tu código `PAN-XXXXX` (o agrega a un amigo por código/correo), acepta la solicitud y prueba crear o recibir widgets compartidos desde **Catálogo** o **Mis widgets**.

> **Nota para compilar desde el código:** Este APK ya viene firmado con la huella SHA-1/SHA-256 registrada en Firebase (`panorama-widgets-d3479`), por lo que el inicio de sesión con Google funciona directo al instalarlo. Si compilas desde Android Studio con otro equipo, deberás registrar tu debug SHA-1 en Firebase Console.
