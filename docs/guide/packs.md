# Crear y mantener paquetes de stickers

**Español** · [English](packs.en.md) · [Inicio](../../README.md)

MemePulse detecta automáticamente el contenido de `packs/` en la rama `main`. Cualquier persona puede descargar el catálogo; para publicar cambios en el repositorio se necesitan permisos de escritura o enviar un pull request.

## 1. Preparar los archivos

| Recurso | Formato | Límite |
| --- | --- | --- |
| Sticker | WebP animado, 512 × 512 px, normalmente en bucle | 500 000 bytes, 10 s y al menos 2 fotogramas |
| Sonido opcional | Opus en contenedor Ogg (`.opus`) | 256 000 bytes, 10 s |
| Icono | PNG, 96 × 96 px | 50 000 bytes |

- Recorta las franjas o encabezados innecesarios. Conserva el contenido del meme, no lo deformes para llenar el cuadrado y utiliza relleno transparente en vez de un borde blanco.
- Si el original tiene un fade inicial, puedes sustituirlo por un fotograma normal, manteniendo la sincronización con el sonido.
- Ajusta la calidad, la frecuencia de fotogramas o la resolución efectiva dentro del lienzo de 512 × 512 para respetar el límite de tamaño.
- El nombre del audio debe coincidir con el del WebP sin la extensión. Ejemplo: `meme_01.webp` y `meme_01.opus`.
- Usa únicamente contenido que puedas compartir y distribuir.

## 2. Crear un paquete nuevo

Crea una carpeta con un nombre único en `packs/` (letras, números, guiones o guiones bajos; de 1 a 80 caracteres). Ejemplo:

```text
packs/
└── memes-varios-vol-2/
    ├── pack.json
    ├── tray.png
    ├── meme_01.webp
    ├── meme_01.opus
    ├── meme_02.webp
    └── meme_03.webp
```

Crea `pack.json` a partir de este ejemplo. El identificador **no puede coincidir con otro paquete**. Una vez publicado, no lo cambies (WhatsApp lo utiliza para reconocer el paquete).

```json
{
  "schema": 1,
  "identifier": "5",
  "name": "Memes variados · Vol. 2",
  "publisher": "MemePulse",
  "order": 5,
  "tray_image_file": "tray.png",
  "temporary": [],
  "emojis": {
    "meme_01": ["😂", "🎵"],
    "meme_02": ["😆"],
    "meme_03": ["😮"]
  }
}
```

| Campo | Uso |
| --- | --- |
| `schema` | Versión de formato del catálogo; debe ser 1. |
| `identifier` | Identificador único y permanente: cadena de 1–80 letras, números, guiones o guiones bajos. |
| `name` | Nombre visible del paquete, máximo 128 caracteres. |
| `publisher` | Publicador, por defecto MemePulse, máximo 128 caracteres. |
| `order` | Orden de presentación (número entero); menor primero. |
| `tray_image_file` | Nombre del icono PNG. |
| `temporary` | Nombres base de los stickers temporales, sin extensión, del más antiguo al más reciente. |
| `emojis` | Opcional: de uno a tres emojis por nombre base. Si se omite, se asigna 😂. |

Los paquetes necesitan entre **3 y 30 stickers activos** para importarse en WhatsApp. Con menos de tres se pueden previsualizar en MemePulse. El catálogo admite hasta 100 paquetes y 100 MiB de archivos activos.

## 3. Agregar, actualizar o retirar stickers

1. Abre la carpeta del paquete existente.
2. Elige el siguiente número libre, con ceros a la izquierda: `meme_06.webp`, por ejemplo.
3. Añade el audio del mismo nombre si existe. Agrega emojis al mapa de `pack.json` si deseas personalizarlos.
4. Publica los cambios del WebP, Opus y JSON en el mismo commit.

Para sustituir un sticker, conserva su nombre base y reemplaza el archivo; si ya no tiene sonido, elimina también ese Opus. Para retirarlo, elimina ambos archivos y su referencia de emojis o temporales. No cambies el identificador del paquete. MemePulse calcula la versión del paquete automáticamente según los recursos activos, sin editar versiones manualmente. No modifiques `legacy_version` ni `legacy_fingerprint` de paquetes antiguos.

## 4. Temporales que se retiran automáticamente

Si todavía no hay tres definitivos, agrega stickers provisionales y marca sus nombres en `temporary`. Por ejemplo:

```json
"temporary": ["meme_02", "meme_03"]
```

| Definitivos | Temporales que se muestran (si existen) |
| ---: | --- |
| 0 | Los 3 más recientes |
| 1 | Los 2 más recientes |
| 2 | Solo el más reciente |
| 3 o más | Ninguno |

Los temporales más antiguos se ocultan conforme agregas definitivos. No se borran sus archivos del repositorio; la app simplemente deja de incluirlos en el paquete activo.

## 5. Publicar

- Puedes preparar cambios desde GitHub web, GitHub Desktop o Git.
- Si eres mantenedor, confirma los archivos en `main`; si no lo eres, crea una rama en tu fork y envía un pull request.
- Opcionalmente, valida el catálogo local con `python3 app/tools/prepare_assets.py` desde la raíz (genera la instantánea offline; no es una publicación).
- Para validar también la estructura de los archivos multimedia, ejecuta `bash app/build.sh --unsigned` con los requisitos de la [guía de desarrollo](../../app/README.md).
- Abre MemePulse y sincroniza desde Ajustes → Catálogo → Sincronizar ahora.
- En WhatsApp, usa el botón **Gestionar paquete** si el contenido antiguo permanece instalado.

No necesitas cambiar el código de Android ni crear una nueva APK para subir stickers.
