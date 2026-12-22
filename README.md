# MemePulse Stickers

Catálogo público de contenido de MemePulse. La aplicación sincroniza desde la rama `main`, descarga archivos de la misma revisión y conserva una copia local para uso sin internet. No hace falta recompilar el APK al agregar o reemplazar stickers.

## Organización

Cada carpeta de `packs/` representa un paquete. Dentro:

- `pack.json`: nombre, identificador estable, orden de presentación, icono, emojis opcionales y lista de temporales (del más viejo al más nuevo).
- `tray.png`: icono PNG de 96×96, máximo 50 KB.
- `meme_01.webp`, `meme_01.opus`: sticker animado y sonido opcional. El nombre base de ambos archivos debe coincidir.

Para agregar un meme, sube los dos archivos con el siguiente número disponible en una sola confirmación (commit), por ejemplo `meme_04.webp` y `meme_04.opus`. El catálogo los detectará automáticamente, sin tocar la configuración. Los archivos se muestran en orden alfabético; usa números con ceros a la izquierda. Opcionalmente agrega emojis por nombre base en `pack.json`. Los nuevos stickers reciben 😂 por defecto.

Cuando existan menos de tres stickers definitivos, se muestran solamente los temporales más recientes necesarios para llegar a tres. Con dos definitivos se oculta el temporal más viejo; con tres o más se ocultan todos. Los archivos temporales se conservan en el repositorio como respaldo; la app no los entrega a WhatsApp. El máximo son 30 stickers activos por paquete; al llegar al límite, crea otro paquete.

## Nuevo paquete

Crea otra carpeta con nombre corto (letras, números, guiones), un `pack.json` con `schema: 1`, `identifier` único y estable, `name`, `publisher`, `order`, `tray_image_file: "tray.png"` y `temporary: []`. Agrega el icono y los stickers. No reutilices identificadores de paquetes previos.

## Formatos

WEBP animado, 512×512, máximo 500 KB, hasta 10 segundos y sin bordes blancos. Audio OPUS opcional, máximo 256 KB y hasta 10 segundos. La app valida los archivos y mantiene el catálogo anterior si no puede sincronizar una revisión completa. WhatsApp requiere al menos tres stickers por paquete. Después de sincronizar, usa el diálogo nativo para administrar/actualizar paquetes instalados si WhatsApp todavía muestra contenido antiguo.

Los archivos multimedia provienen de clips compartidos por el usuario; no se concede una licencia sobre material de terceros.

## Código fuente Android

El proyecto de MemePulse está en [`app/`](app/); incluye código, recursos, pruebas y scripts de construcción. La copia local del catálogo se genera desde `packs/` al compilar, sin duplicar archivos en el repositorio. Consulta [la guía de compilación y firma](app/README.md).

Los cambios de la aplicación pueden iniciar GitHub Actions; los cambios únicamente en `packs/` se descargan dinámicamente y no necesitan otro APK. Las versiones instalables se publican por etiqueta con la firma original; esa clave privada se mantiene fuera de Git.
