# Política de privacidad de MemePulse

**Última actualización:** 22 de diciembre de 2026  
**Aplicación:** MemePulse 7.0 (Android; `io.github.nuanki.memepulse`)

MemePulse es una aplicación para explorar, previsualizar e importar paquetes de stickers a WhatsApp. Esta política describe el funcionamiento de la aplicación y su catálogo público.

## 1. Datos que utiliza la aplicación

MemePulse no solicita crear una cuenta ni iniciar sesión. No incorpora publicidad, herramientas de analítica, SDK de seguimiento ni un servicio propio de recopilación de datos personales.

No solicita acceso a los contactos, mensajes, número de teléfono, ubicación, cámara, micrófono ni acceso general a fotografías personales. Studio permite seleccionar voluntariamente vídeos o archivos de audio mediante el selector del sistema. Tampoco lee el contenido de las conversaciones de WhatsApp.

La aplicación guarda en su almacenamiento privado de Android:

- Preferencias de tema, color, sonido, movimiento y sincronización automática.
- El catálogo de stickers descargado, sus imágenes, audios, versiones e identificadores de archivos.
- La fecha y hora de la última sincronización correcta.

- Studio conserva localmente copias de los archivos que el usuario selecciona (hasta 250 MB por archivo), instrucciones de edición y stickers/sonidos generados. No sube contenido personal a GitHub. Las copias y proyectos se eliminan al borrar los datos de la app. Los stickers solo se comparten con WhatsApp mediante su integración de paquetes cuando el usuario añade un paquete.

Estos datos se utilizan para mostrar el catálogo, mantener las preferencias y permitir el funcionamiento sin conexión. No se envían al desarrollador. El manifiesto de Android desactiva la copia de seguridad automática de la aplicación.

## 2. Conexiones y sincronización con GitHub

Para actualizar el catálogo, MemePulse solicita archivos públicos por HTTPS desde `api.github.com` y `raw.githubusercontent.com`. Las solicitudes incluyen las rutas de los recursos públicos y un encabezado de identificación de la versión de la aplicación (`MemePulse/7.0`). No necesitan una cuenta de GitHub ni incluyen un identificador personal generado por MemePulse. La sincronización automática está activada inicialmente y puede deshabilitarse en los ajustes; también se puede actualizar el catálogo manualmente.

GitHub y su infraestructura pueden recibir información técnica habitual de una conexión, como la dirección IP, la fecha y hora de la solicitud y los encabezados HTTP. Su tratamiento y conservación se rigen por la [Declaración de privacidad de GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement). MemePulse no controla esos registros.

## 3. Integración con WhatsApp

MemePulse comprueba localmente si WhatsApp o WhatsApp Business están instalados y si sus paquetes de stickers están añadidos. Utiliza las interfaces de Android y de WhatsApp para consultar este estado y abrir el diálogo de gestión de paquetes.

Para importar o actualizar un paquete, la aplicación proporciona sus identificadores, nombres, iconos, emojis, imágenes y sonidos mediante un proveedor de contenido de solo lectura protegido por el permiso de lectura de stickers de WhatsApp. No transmite a GitHub el estado de los paquetes instalados ni accede a los mensajes de los usuarios.

WhatsApp gestiona por su cuenta la importación, el almacenamiento y el envío de stickers a otras personas. Su uso se rige por la [Política de privacidad de WhatsApp](https://www.whatsapp.com/legal/privacy-policy?lang=es).

Si se abre el repositorio o un enlace de actualización de WhatsApp desde MemePulse, el navegador o la tienda correspondiente gestiona esa visita conforme a su propia política de privacidad.

## 4. Permisos, conservación y control de los datos

El único permiso de uso declarado por MemePulse es `INTERNET`, necesario para descargar el catálogo. La aplicación declara además la visibilidad de las dos aplicaciones de WhatsApp y de sus proveedores de consulta de stickers.

Las preferencias y el catálogo se conservan en el dispositivo hasta que se sustituyen o se eliminan los datos de la aplicación. Los archivos antiguos del catálogo que ya no se utilizan pueden eliminarse tras siete días cuando se incorpora una nueva revisión. Puedes:

- Desactivar la sincronización automática en los ajustes de MemePulse.
- Restablecer las preferencias desde los ajustes de la aplicación.
- Borrar todos los datos locales de MemePulse desde los ajustes de Android o desinstalar la aplicación.

Los stickers ya importados a WhatsApp pueden mantenerse allí independientemente de MemePulse; se administran en WhatsApp. Borrar los datos de MemePulse no elimina registros de conexión que puedan conservar terceros.

## 5. Publicidad y uso comercial de datos

La aplicación no vende datos personales ni los utiliza para publicidad personalizada. No mantiene una base de datos propia con perfiles de usuarios.

## 6. Contacto y cambios

Para consultas sobre privacidad, dudas o notificación de posibles problemas, contacta con el mantenedor mediante el [repositorio oficial de MemePulse](https://github.com/NuanKi/MemePulse-Stickers/issues). Las incidencias de un repositorio público pueden ser visibles para otras personas; evita incluir teléfonos, correos personales, conversaciones u otra información sensible.

Si cambia la forma de tratar datos, esta política se actualizará en el repositorio y se revisará la fecha indicada al inicio.

El [código fuente de la aplicación](app/) está disponible para consultar cómo se implementan la sincronización, el almacenamiento y la integración con WhatsApp.

---

## English

**Last updated:** December 22, 2026  
**Application:** MemePulse 7.0 (Android; `io.github.nuanki.memepulse`)

MemePulse lets users explore, preview and import sticker packs into WhatsApp. This policy describes the app and its public catalogue.

### Data used by the app

MemePulse requires no account or login and includes no ads, analytics, tracking SDKs or developer-run personal data collection service. It does not request access to contacts, messages, phone number, location, camera, microphone or broad access to personal photos. Studio lets users explicitly select individual video and audio files through the system picker. It does not read WhatsApp conversations.

App-private Android storage contains theme, accent, sound, motion and auto-sync preferences; downloaded catalogue assets, versions and file identifiers; and the time of the last successful sync. Studio also keeps private copies of explicitly selected files (up to 250 MB each), edit instructions, and rendered stickers and sounds. Personal files are not uploaded to GitHub. Clearing app data removes these local copies and projects. Sticker packs are provided to WhatsApp through its pack integration when the user adds a pack. These are used to display content, retain preferences and support offline access, and are not sent to the developer. Automatic Android app backup is disabled.

### GitHub synchronization

MemePulse downloads public resources over HTTPS from `api.github.com` and `raw.githubusercontent.com`. Requests include public resource paths and the application version user-agent (`MemePulse/7.0`), and do not require a GitHub account or a personal identifier generated by the app. Automatic sync is enabled by default and can be disabled in Settings; manual sync remains available.

GitHub and its infrastructure may receive ordinary connection details such as IP addresses, request times and HTTP headers. Their processing and retention are governed by the [GitHub Privacy Statement](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement). MemePulse does not control those logs.

### WhatsApp integration

MemePulse checks locally whether WhatsApp and WhatsApp Business are installed and whether packs have been added. It uses Android and WhatsApp interfaces to query pack status and launch native pack management dialogs.

A read-only content provider protected by WhatsApp's sticker read permission exposes pack identifiers, names, icons, emojis, sticker images and optional sound files. The app does not send installed pack status to GitHub and does not access user messages.

WhatsApp independently manages the import, storage and sending of stickers under its [Privacy Policy](https://www.whatsapp.com/legal/privacy-policy). If users open a repository or update link, the browser or store manages that visit under its own policies.

### Permissions, retention and controls

The only declared Android use permission is `INTERNET`, for catalogue downloads. The app also declares package visibility for WhatsApp and WhatsApp Business and their sticker status providers.

Preferences and catalogue assets remain on the device until replaced or deleted. Unused old catalogue files may be removed after seven days when a new revision is adopted. Users can disable auto-sync, reset preferences in MemePulse, or clear all local app data in Android Settings or by uninstalling. Stickers already imported into WhatsApp may remain there independently and must be managed in WhatsApp. Removing MemePulse data does not delete connection records retained by third parties.

### Advertising and contact

MemePulse does not sell personal data, use it for personalized advertising or maintain its own database of user profiles.

For questions or potential privacy concerns, contact the maintainer through the [official repository's issues](https://github.com/NuanKi/MemePulse-Stickers/issues). Public issues can be visible to others; avoid including sensitive information. This policy and its update date will be revised if data practices change. The [Android source code](app/) is available for inspection.

[Volver a español](#política-de-privacidad-de-memepulse)
