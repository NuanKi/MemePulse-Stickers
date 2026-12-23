<div align="center">

<img src="docs/images/memepulse.png" width="112" height="112" alt="MemePulse">

# MemePulse

**Stickers que cobran vida, con animación y sonido.**

**Español** · [English](readme/README.en.md) · [Português (Brasil)](readme/README.pt-BR.md) · [Français](readme/README.fr.md) · [Deutsch](readme/README.de.md) · [Italiano](readme/README.it.md) · [日本語](readme/README.ja.md) · [한국어](readme/README.ko.md) · [简体中文](readme/README.zh-CN.md) · [繁體中文](readme/README.zh-TW.md) · [Русский](readme/README.ru.md) · [Українська](readme/README.uk.md) · [Türkçe](readme/README.tr.md) · [العربية](readme/README.ar.md)

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#) [![MemePulse](https://img.shields.io/badge/MemePulse-7.7-8B5CC6)](CHANGELOG.md) [![Android APK](https://github.com/NuanKi/MemePulse-Stickers/actions/workflows/android.yml/badge.svg)](https://github.com/NuanKi/MemePulse-Stickers/actions/workflows/android.yml)

[Características](#características) · [Instalación](#instalación) · [Crear paquetes](docs/guide/packs.md) · [Privacidad](PRIVACY.md) · [Documentación](#documentación)

</div>

MemePulse es una aplicación Android nativa para explorar, previsualizar e importar stickers animados con audio a WhatsApp y WhatsApp Business. El catálogo público vive en GitHub y se actualiza sin que tengas que reinstalar la aplicación.

## Características

| | |
| --- | --- |
| **Animación y sonido** · Previsualiza cada sticker y su audio antes de añadirlo. | **Catálogo dinámico** · Recibe stickers nuevos sin actualizar el APK. |
| **Gestión de paquetes** · Añade o administra paquetes con el diálogo nativo de WhatsApp. | **Modo sin conexión** · Conserva la última revisión completa en tu dispositivo. |
| **Personalización** · Interfaz inspirada en Adwaita, temas claro/oscuro/sistema y ocho colores de acento compartidos entre temas. | **Accesibilidad** · Controles de audio, movimiento y sincronización automática. |
| **Temporales automáticos** · Los provisionales se ocultan a medida que un paquete alcanza tres stickers definitivos. | **Privacidad** · Sin cuentas, publicidad ni analítica propia. |

## MemePulse Studio

Desde **Studio · Crear stickers**, importa un video y trabaja sin conexión: recorta el tiempo y las franjas, divide compilaciones, recorre y modifica fotogramas, sustituye el fade inicial, controla la velocidad y añade texto o audio. Alterna **Ajustar** (imagen completa, fondo transparente) y **Rellenar** (cuadrado completo con recorte). Guarda proyectos y paquetes privados sin publicarlos en GitHub. El modo automático prioriza los FPS y puedes estimar o comprobar el peso exacto antes de exportar.

[Guía del editor (ES / EN)](docs/guide/studio.md)

## Instalación

- Android 8.0 (API 26) o superior.
- WhatsApp o WhatsApp Business actualizados para importar paquetes; la reproducción de sonido dentro de WhatsApp depende de la compatibilidad de su versión.
- Consulta la sección [Releases](https://github.com/NuanKi/MemePulse-Stickers/releases) para publicaciones firmadas cuando estén disponibles. También puedes compilar el código siguiendo la [guía de desarrollo](app/README.md). Los artefactos sin firma de GitHub Actions no son APK instalables.

> **Migración a 6.0:** MemePulse utiliza ahora el identificador `io.github.nuanki.memepulse`. Android instala esta versión como una aplicación independiente de 5.0. Configura tus preferencias e importa los paquetes de nuevo; después puedes retirar la instalación anterior. No se trasladan automáticamente los ajustes ni los paquetes importados.

## Catálogo

| Carpeta | Contenido |
| --- | --- |
| [Dragon Ball Z · Vol. 1](packs/dragon-ball-z-vol-1/) | Memes de Dragon Ball Z. |
| [Dragon Ball Z · Vol. 2](packs/dragon-ball-z-vol-2/) | Segunda colección. |
| [Dragon Ball Z · Vol. 3](packs/dragon-ball-z-vol-3/) | Tercera colección. |
| [Memes variados · Vol. 1](packs/memes-variados-vol-1/) | Memes de distintas temáticas. |

Cada carpeta de `packs/` contiene su configuración, icono, imágenes animadas y audios. Los cambios en `main` se detectan automáticamente; solo los archivos nuevos o modificados se descargan. Para contribuir, consulta **[la guía completa de creación y mantenimiento de paquetes](docs/guide/packs.md)**, con un ejemplo de `pack.json`, requisitos, temporales, validación y publicación.

## Privacidad

MemePulse no solicita cuentas ni incorpora publicidad, analítica o seguimiento propio. Las preferencias y el catálogo se guardan en el dispositivo. La sincronización utiliza HTTPS y el repositorio público de GitHub.

[Leer la política de privacidad completa](PRIVACY.md).

## Documentación

| Documento | Contenido |
| --- | --- |
| [Guía de paquetes](docs/guide/packs.md) | Crear, editar o retirar stickers; preparar los archivos y gestionar temporales. |
| [Código Android y compilación](app/README.md) | Requisitos, construcción, pruebas y firma. |
| [Política de privacidad](PRIVACY.md) | Datos, permisos e integración con GitHub y WhatsApp. |
| [Registro de cambios](CHANGELOG.md) | Cambios por versión y migración. |
| [Contribuir](CONTRIBUTING.md) | Cómo proponer cambios y enviar incidencias. |
| [GitHub Actions](https://github.com/NuanKi/MemePulse-Stickers/actions) | Resultados de las compilaciones y pruebas automatizadas. |

## Compilar desde el código fuente

Necesitas JDK 17 o 21, Python 3, Android SDK Platform 35 y Build Tools 35.0.0. Configura `ANDROID_HOME` o `ANDROID_SDK_ROOT` y ejecuta:

```bash
git clone https://github.com/NuanKi/MemePulse-Stickers.git
cd MemePulse-Stickers
bash app/build.sh --unsigned
```

El script genera una copia de respaldo del catálogo, ejecuta las pruebas y construye el APK sin firma. La [guía de compilación y firma](app/README.md) explica cómo crear versiones instalables. La clave privada de firma no pertenece al repositorio.

## Contribuciones

¿Encontraste un error o quieres proponer un paquete? Consulta [CONTRIBUTING.md](CONTRIBUTING.md) y las [incidencias de GitHub](https://github.com/NuanKi/MemePulse-Stickers/issues). Los archivos multimedia de terceros siguen sujetos a los derechos de sus respectivos titulares.

La interfaz está disponible en **español (predeterminado) e inglés**, seleccionables en Ajustes → Idioma. Las demás lenguas corresponden a la documentación.
