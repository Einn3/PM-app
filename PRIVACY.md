# Política de privacidad de Trazos (borrador)

> Borrador basado en el código de la app. Revísalo y ajústalo antes de publicarlo; no es asesoría legal.

**Última actualización:** _(fecha)_ · **Contacto:** _(tu correo)_

## Qué hace la app
Trazos es una app para gestionar contraseñas y otros secretos guardados en **tu propio servidor NodeWarden**.

## Datos
- La app se conecta únicamente al servidor que tú configuras. **El desarrollador no opera servidores, no recibe ni almacena tus datos.**
- Tu contraseña maestra se usa en el dispositivo para derivar las claves y descifrar tu bóveda.
- Una copia cifrada de tu bóveda y los datos de sesión se guardan en el dispositivo para uso sin conexión.
- Si activas los íconos de sitios, la app los pide **a tu propio servidor**, no a terceros.
- La app no incluye SDKs de analítica, publicidad ni rastreo.
- La app guarda en el dispositivo un **registro de actividad** (tipo de acción, tipo de elemento, hora, y el correo y servidor al iniciar sesión). **No guarda contraseñas ni nombres de elementos, carpetas o archivos.** Se borra al cerrar sesión.

## Permisos
- **Internet / estado de red:** sincronizar con tu servidor.
- **Cámara:** escanear códigos QR (2FA, Wi-Fi). Las imágenes no se guardan ni se envían.
- **Biometría:** desbloquear la app con tu huella o rostro; la biometría la gestiona Android.

## Portapapeles
Los valores copiados se marcan como sensibles y se borran tras el tiempo que configures.

## Copias de seguridad
La app excluye sus datos de las copias de seguridad de Android.

## Eliminación de datos
Cerrar sesión borra los datos locales. Los datos del servidor los administras tú.
