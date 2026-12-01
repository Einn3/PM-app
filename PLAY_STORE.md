# Publicar en Google Play

## 1. Keystore de subida (una sola vez)
El alias debe ser `upload` (lo exige `app/build.gradle.kts`).

    keytool -genkeypair -v -keystore upload.jks -alias upload \
      -keyalg RSA -keysize 2048 -validity 10000

**Guarda `upload.jks` y sus contraseñas en un lugar seguro y NUNCA lo subas al repo.**
Con Play App Signing, si pierdes la llave de subida se puede restablecer desde la consola, pero conviene tener respaldo.

## 2. Secrets de GitHub
En *Settings > Secrets and variables > Actions* crea:

| Secret | Valor |
| --- | --- |
| `KEYSTORE_BASE64` | `base64 -w0 upload.jks` |
| `STORE_PASSWORD` | contraseña del keystore |
| `KEY_PASSWORD` | contraseña de la llave |

## 3. Generar el AAB
*Actions > Release AAB > Run workflow*. Descarga el artifact `app-release-aab` y súbelo a Play Console.
El `versionCode` sube solo con cada ejecución.

## 4. Checklist de Play Console
- [ ] Cuenta de desarrollador y verificación de identidad.
- [ ] **Política de privacidad** publicada en una URL (borrador en `PRIVACY.md`).
- [ ] Formulario **Seguridad de los datos** (ver `PRIVACY.md`).
- [ ] Clasificación de contenido.
- [ ] Ficha: descripción, ícono 512x512, gráfico de funciones 1024x500 y capturas.
- [ ] Prueba cerrada con el número de testers que Play exija a cuentas nuevas antes de producción.
- [ ] Aclarar en la ficha que es un **cliente no oficial** y confirmar que la licencia/marca de NodeWarden permite usar el nombre.

> Aviso: el `applicationId` (`com.einn3.nodewarden`) no se puede cambiar después de la primera subida.
