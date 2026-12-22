# MemePulse

MemePulse es una aplicación Android para explorar, previsualizar e importar paquetes de stickers animados con sonido a WhatsApp y WhatsApp Business. Este repositorio contiene el código fuente de la aplicación y su catálogo público de stickers.

## Características

- Catálogo dinámico: agrega stickers desde GitHub sin recompilar ni reinstalar la aplicación.
- Paquetes de stickers animados con sonido opcional, sin bordes blancos.
- Previsualización de animaciones y audio.
- Gestión de paquetes mediante el diálogo nativo de WhatsApp.
- Interfaz inspirada en Adwaita, con temas claro, oscuro y del sistema, color de acento y opciones de accesibilidad.
- Sincronización automática o manual y copia local para uso sin conexión.

**Aplicación actual:** MemePulse 5.0 · Android 8.0 (API 26) o superior.

## Privacidad

MemePulse no requiere cuentas ni incorpora publicidad, analítica o seguimiento propio. La conexión a internet se utiliza para descargar el catálogo público alojado en GitHub. Las preferencias y los archivos de los stickers se guardan localmente en el dispositivo.

Consulta la [política de privacidad completa](PRIVACY.md) para conocer los datos utilizados, los permisos, la integración con WhatsApp y las opciones para controlar y eliminar los datos.

## Estructura del repositorio

| Ruta | Contenido |
| --- | --- |
| [`app/`](app/) | Código fuente Android, recursos, pruebas y scripts de compilación. |
| [`packs/`](packs/) | Catálogo de paquetes y archivos multimedia. |
| [`.github/workflows/`](.github/workflows/) | Automatización de pruebas, compilación y preparación de publicaciones. |
| [`PRIVACY.md`](PRIVACY.md) | Política de privacidad. |

## Actualizar el catálogo

La aplicación sincroniza desde la rama `main`, descarga los recursos de una misma revisión, verifica su integridad y conserva una copia local. No es necesario recompilar el APK al agregar o sustituir stickers.

Cada carpeta de `packs/` representa un paquete y contiene:

- `pack.json`: nombre, identificador estable, orden, icono, emojis opcionales y lista de temporales (del más viejo al más nuevo).
- `tray.png`: icono PNG de 96×96, máximo 50 KB.
- `meme_01.webp`, `meme_01.opus`: sticker animado y sonido opcional. El nombre base de ambos archivos debe coincidir.

Para agregar un meme, sube el WebP y, si tiene sonido, el Opus con el siguiente número disponible en un mismo commit; por ejemplo, `meme_06.webp` y `meme_06.opus`. El catálogo detecta los nuevos stickers automáticamente. Se muestran en orden alfabético: usa números con ceros a la izquierda. Opcionalmente, agrega emojis por nombre base en `pack.json`; de lo contrario, se asigna 😂.

### Stickers temporales

WhatsApp requiere al menos tres stickers por paquete. Para permitir paquetes con menos de tres stickers definitivos, MemePulse utiliza los temporales más recientes necesarios:

| Stickers definitivos | Temporales activos |
| ---: | ---: |
| 0 | 3 |
| 1 | 2 |
| 2 | 1 |
| 3 o más | 0 |

Los valores de la tabla se aplican cuando hay suficientes temporales disponibles. La lista `temporary` de `pack.json` se ordena del más viejo al más nuevo. Los temporales dejan de aparecer a medida que se agregan stickers definitivos, pero sus archivos se conservan en el repositorio como respaldo. El máximo es de 30 stickers activos por paquete.

### Crear un paquete

Crea una carpeta de nombre corto (letras, números y guiones) con un `pack.json` que incluya `schema: 1`, un `identifier` único y estable, `name`, `publisher`, `order`, `tray_image_file: "tray.png"` y `temporary: []`. Agrega el icono y los stickers. No reutilices identificadores de paquetes anteriores.

### Formatos

| Archivo | Requisitos |
| --- | --- |
| Sticker animado | WebP, 512×512, máximo 500 KB, hasta 10 segundos, sin bordes blancos. |
| Audio (opcional) | Opus, máximo 256 KB, hasta 10 segundos. |
| Icono de paquete | PNG, 96×96, máximo 50 KB. |

La app mantiene la revisión anterior si no puede sincronizar una revisión completa. Después de sincronizar, usa el diálogo nativo para administrar o actualizar los paquetes instalados si WhatsApp todavía muestra contenido anterior.

## Compilar la aplicación

Consulta la [guía de compilación y firma](app/README.md) para los requisitos, comandos, pruebas y configuración de publicaciones.

La copia de respaldo del catálogo se genera desde `packs/` durante la compilación, sin duplicar los archivos multimedia en Git. [GitHub Actions](https://github.com/NuanKi/MemePulse-Stickers/actions) valida los cambios de la aplicación y genera un APK sin firma. Los cambios únicamente en `packs/` no requieren una nueva compilación.

La publicación automática de versiones instalables mediante etiquetas requiere configurar los secretos de firma correspondientes. La clave original se mantiene fuera de Git.

## Contenido y contribuciones

Los archivos multimedia del catálogo proceden de clips compartidos por el usuario. No se concede una licencia sobre el material de terceros. Para informar de errores, solicitar cambios o comunicar problemas relacionados con el contenido o la privacidad, utiliza las [incidencias del repositorio](https://github.com/NuanKi/MemePulse-Stickers/issues).
