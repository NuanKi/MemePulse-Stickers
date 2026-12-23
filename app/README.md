# MemePulse Android

Aplicación nativa en Java, UI inspirada en Adwaita, Android 8+ (API 26), catálogo de GitHub dinámico, previsualización y audio, integración con WhatsApp y WhatsApp Business mediante ContentProvider e intent nativo. El código, recursos y pruebas están en esta carpeta. El catálogo de stickers está en `../packs/`.

## Compilar

Requisitos: JDK 17 o 21, Python 3, Android SDK Platform 35 y Build Tools 35.0.0. Configura `ANDROID_HOME` (o `ANDROID_SDK_ROOT`).

```bash
sdkmanager "platforms;android-35" "build-tools;35.0.0"
bash app/build.sh --unsigned
```

El script prepara una instantánea de los paquetes actuales en `app/build/assets`, aplica la misma regla de temporales que la app, comprueba tamaños y formatos, ejecuta las pruebas y crea `app/build/MemePulse-unsigned.apk`. Los assets generados no se duplican en Git. El APK sin firma no se puede instalar; es un producto de CI para pruebas de compilación.

## Firma y publicación

La clave original de MemePulse **no forma parte de este repositorio**. La versión 6.0 usa el nuevo identificador `io.github.nuanki.memepulse` y conserva la firma original; se instala independientemente de la versión 5.0 (`local.dbzmemes.pack2`). Para actualizar instalaciones de 6.0 o posteriores con el mismo ID, utiliza siempre esa misma clave.

Define fuera de Git las variables `MEMEPULSE_KEYSTORE` (ruta absoluta), `MEMEPULSE_STOREPASS`, `MEMEPULSE_KEYPASS` y, si es necesario, `MEMEPULSE_KEY_ALIAS`. Ejecuta:

```bash
bash app/sign.sh
```

La firma se verifica contra la huella pública del certificado original. Si no coincide, se rechaza el APK.

GitHub Actions valida y compila los cambios de `app/`. Los cambios únicamente en `packs/` no generan un APK nuevo. Para publicar una versión firmada automáticamente al subir una nueva versión numérica a `main` o mediante una etiqueta `vX.Y`, configura primero un entorno de GitHub Actions llamado `release` con los secretos `MEMEPULSE_SIGNING_KEY_B64` (keystore original en base64, no un archivo del repo), `MEMEPULSE_STOREPASS`, `MEMEPULSE_KEYPASS` y opcionalmente `MEMEPULSE_KEY_ALIAS`. Protege el entorno y autoriza únicamente la rama main y etiquetas de publicación. Nunca publiques esos valores ni el archivo de clave. Sin esos secretos, CI puede compilar pero no publicar una actualización instalable.

En cada release cambia `android:versionCode` de forma ascendente y actualiza `android:versionName` en `AndroidManifest.xml`; la etiqueta debe coincidir con `versionName`. El workflow firma el artefacto ya probado y publica el APK verificado en Releases. En main crea la etiqueta de la nueva versión si aún no existe; nunca reemplaza una publicación existente. Los cambios con una versión -preview no se publican automáticamente desde main.

## Catálogo dinámico

La copia incluida en cada compilación es un respaldo sin conexión y la primera sincronización utiliza sus archivos si coinciden con GitHub. Las sincronizaciones posteriores descargan solo blobs nuevos, verifican la integridad, conservan el último catálogo completo y actualizan la versión de cada paquete cuando cambian sus recursos. El proveedor de WhatsApp no usa red. Los stickers temporales quedan en GitHub y se ocultan al llegar al mínimo de stickers definitivos.

Para añadir nuevos memes, basta con actualizar `../packs/` (no tocar esta carpeta). Consulta la [guía para crear paquetes](../docs/guide/packs.md) ([English](../docs/guide/packs.en.md)).

## Studio

El editor trabaja sin conexión con APIs nativas de Android, sin descargar motores externos ni incluir ejecutables FFmpeg en el APK. Usa MediaMetadataRetriever para fotogramas, Canvas para encuadre y texto, compresión WebP de Bitmap y ensamblaje RIFF animado; MediaExtractor/MediaCodec y MediaMuxer para audio Opus (API 29+). Android 8/9 puede exportar sin audio. El catálogo y los paquetes privados tienen almacenamiento separado y los dos usan el proveedor autorizado de WhatsApp.

Las pruebas JVM incluyen geometría Ajustar/Rellenar, cronología y estructura WebP. La decodificación, temporización, codificación y reproducción real dependen de los códecs del dispositivo; deben comprobarse en Android antes de considerar el editor estable. Consulta [la guía Studio](../docs/guide/studio.md).

### Iconografía

Los iconos de interfaz usan el archivo original Font Awesome Free 6.7.2 Solid, incluido localmente en `assets/fonts/`. La fuente está distribuida bajo SIL Open Font License 1.1; su aviso completo se incluye en el APK. No requiere conexión a Internet. El icono de marca de MemePulse y los stickers no se modifican.

### Idiomas / Languages

En **Ajustes → Idioma**, el usuario puede elegir Español (predeterminado) o English. La selección se guarda localmente y se aplica también a Studio; no cambia los nombres de paquetes ni el contenido creado por el usuario. Los textos de la aplicación están en `res/values/strings.xml` y `res/values-en/strings.xml`. Ejecuta `python3 app/tools/check_localization.py` desde la raíz del repositorio para comprobar la cobertura de recursos.

Choose Español (default) or English from **Settings → Language**. The selection is stored locally and also applies to Studio; pack names and user content remain unchanged.

### Paleta de acento

Los ocho tonos de acento son iguales en claro y oscuro; los textos e iconos pequeños usan un tono de contraste del mismo color. Las pruebas verifican igualdad y contraste AA.
