# Registro de cambios / Changelog

## 7.7 — Studio & UX

**Español**
- Studio rediseñado: previsualización fija, línea de tiempo desplazable con zoom y miniaturas, forma de onda, controles de fotogramas y reproducción desde un punto de selección.
- Exportación WebP de 512 × 512 con FPS y calidad manuales o automáticos; el modo automático da prioridad a la fluidez. Estimación de tamaño y comprobación exacta antes de exportar.
- Iconografía oficial Font Awesome Free 6.7.2, controles centrados y estados de selección coherentes.
- Ajustes de idioma Español / English para toda la interfaz; ocho colores de acento idénticos en claro y oscuro con contraste legible.
- Misma firma e identificador; conserva paquetes, proyectos y preferencias existentes.

**English**
- Redesigned Studio with a zoomable timeline, thumbnails, waveforms, frame controls, and preview start selection.
- Automatic/manual frame rate and WebP quality, smoothness-first auto mode, size estimation and exact size check before export.
- Official Font Awesome icons, English/Spanish UI, and one shared accent palette for both themes.
- Compatible with existing MemePulse 6.0+ installations.

**Validación / Validation:** Compilación, pruebas automatizadas, recursos bilingües y firma verificados. La reproducción multimedia y la apariencia final aún requieren comprobación en Android real. Build, automated tests, bilingual resources and signature verified; final device media/UI validation is pending.

## 7.0 — Studio

- Editor local de video con línea de tiempo, miniaturas, zoom, recorte de tiempo e imagen, ajuste/relleno, división en proyectos, edición de fotogramas, sustitución del fade, texto, velocidad y audio.
- Conversión a WebP animado con optimización de tamaño y sonido Opus en Android 10+.
- Proyectos persistentes, deshacer/rehacer durante la sesión y paquetes privados independientes del catálogo.
- Se conserva el ID y la firma de 6.0.

**English:** On-device video sticker editor, timeline and frame tools, fit/fill, split, crop, text, speed, optional Opus audio, saved projects and private packs. Existing 6.0 installs can update in place.

## 6.0

**Español**
- Nueva identidad Android: `io.github.nuanki.memepulse` y autoridad del proveedor de stickers correspondiente.
- Nuevo icono morado adaptativo con variante monocromática compatible con lanzadores temáticos.
- Guía de creación de paquetes en Markdown, enlazada desde Ajustes → Información → Crear paquetes.
- Enlace a la política de privacidad en Ajustes y metadatos del proveedor de stickers.
- README multilingüe, documentación del catálogo en español e inglés.

Esta versión se instala como una app independiente de 5.0. Reimporta los paquetes desde la nueva aplicación; los ajustes de la instalación antigua no se transfieren.

**English**
- New Android application ID and matching sticker provider authority.
- New purple adaptive icon with a themed monochrome variant.
- Pack creation documentation linked from Settings, and privacy links.
- Multilingual README and Spanish/English catalogue guides.

Version 6.0 installs separately from 5.0. Reimport packs and configure preferences in the new app.

## 5.0

- Catálogo dinámico de GitHub con validación de archivos, sincronización y caché offline.
- Temporales automáticos y versionado por contenido.
- Dynamic catalogue, offline fallback, temporary stickers and content-based versioning.
