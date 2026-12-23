package io.github.nuanki.memepulse;

import android.content.Context;
import android.content.res.Configuration;
import android.os.LocaleList;
import java.util.Locale;

/** Per-app locale, independent of device language. Spanish is the default. */
final class LocaleSettings {
    static final String KEY="language", ES="es", EN="en";
    static String language(Context context){
        String value=context.getSharedPreferences("preferences",Context.MODE_PRIVATE).getString(KEY,ES);
        return EN.equals(value)?EN:ES;
    }
    static Context wrap(Context base){
        Locale locale=Locale.forLanguageTag(language(base));
        Configuration config=new Configuration(base.getResources().getConfiguration());
        config.setLocales(new LocaleList(locale));
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }
    static String diagnostic(Context c,String message){
        if(message==null||message.isEmpty())return c.getString(R.string.ui_error_inesperado);
        switch(message){
            case "Video inválido o demasiado corto":return c.getString(R.string.ui_video_invalido_o_demasiado_corto);
            case "Cancelado":return c.getString(R.string.ui_cancelado);
            case "No se pudo leer un fotograma":return c.getString(R.string.ui_no_se_pudo_leer_un_fotograma);
            case "Recorte demasiado pequeño":return c.getString(R.string.ui_recorte_demasiado_pequeno);
            case "No se pudo comprimir WebP":return c.getString(R.string.ui_no_se_pudo_comprimir_webp);
            case "Analizando movimiento y calidad":return c.getString(R.string.ui_analizando_movimiento_y_calidad);
            case "Selecciona entre 0.1 y 10 segundos de resultado":return c.getString(R.string.ui_selecciona_entre_0_1_y_10_segundos_de_resultado);
            case "Los ajustes elegidos no caben en 500 KB sin reducir la resolución. Usa FPS o calidad automáticos, o acorta el clip.":return c.getString(R.string.ui_los_ajustes_elegidos_no_caben_en_500_kb_sin_reducir_la_resolucion_usa_fps);
            case "No cabe en 500 KB con la calidad mínima automática. Acorta el clip o elige una calidad manual menor.":return c.getString(R.string.ui_no_cabe_en_500_kb_con_la_calidad_minima_automatica_acorta_el_clip_o_elige);
            case "Preparando audio…":return c.getString(R.string.ui_preparando_audio);
            case "Intervalo de audio no válido":return c.getString(R.string.ui_intervalo_de_audio_no_valido);
            case "Se agotó el tiempo al leer el audio":return c.getString(R.string.ui_se_agoto_el_tiempo_al_leer_el_audio);
            case "Formato PCM no compatible":return c.getString(R.string.ui_formato_pcm_no_compatible);
            case "La exportación Opus requiere Android 10 o posterior. Puedes exportar sin audio.":return c.getString(R.string.ui_la_exportacion_opus_requiere_android_10_o_posterior_puedes_exportar_sin_a);
            case "Se agotó el tiempo al crear el sonido":return c.getString(R.string.ui_se_agoto_el_tiempo_al_crear_el_sonido);
            case "No se inicializó Opus":return c.getString(R.string.ui_no_se_inicializo_opus);
            case "Conserva al menos dos fotogramas.":return c.getString(R.string.ui_conserva_al_menos_dos_fotogramas);
            case "Analizando fotogramas":return c.getString(R.string.ui_analizando_fotogramas);
            case "Selecciona entre 0.1 y 10 segundos.":return c.getString(R.string.ui_selecciona_entre_0_1_y_10_segundos);
            case "Archivo no válido":return c.getString(R.string.ui_archivo_no_valido);
            case "No se encuentra el original":return c.getString(R.string.ui_no_se_encuentra_el_original);
            case "No se pudo leer el archivo":return c.getString(R.string.ui_no_se_pudo_leer_el_archivo);
            case "El máximo por archivo es 250 MB":return c.getString(R.string.ui_el_maximo_por_archivo_es_250_mb);
            case "Archivo vacío":return c.getString(R.string.ui_archivo_vacio);
            case "Proyecto no válido":return c.getString(R.string.ui_proyecto_no_valido);
            case "Paquete no válido":return c.getString(R.string.ui_paquete_no_valido);
            case "No se pudo crear paquete":return c.getString(R.string.ui_no_se_pudo_crear_paquete);
            case "El paquete ya tiene 30 stickers":return c.getString(R.string.ui_el_paquete_ya_tiene_30_stickers);
            case "Archivo no disponible":return c.getString(R.string.ui_archivo_no_disponible);
            case "Catálogo actualizado":return c.getString(R.string.ui_catalogo_actualizado);
            case "Catálogo al día":return c.getString(R.string.ui_catalogo_al_dia);
            case "Sin sincronizar · copia local disponible":return c.getString(R.string.ui_sin_sincronizar_copia_local_disponible);
            case "No se pudieron cargar los paquetes":return c.getString(R.string.ui_no_se_pudieron_cargar_los_paquetes);
            case "URI no válida":return c.getString(R.string.ui_uri_no_valida);
            case "Solo lectura":return c.getString(R.string.ui_solo_lectura);
            case "Frame inválido":return c.getString(R.string.ui_frame_invalido);
            case "WebP inválido":return c.getString(R.string.ui_webp_invalido);
            case "No hay imagen WebP":return c.getString(R.string.ui_no_hay_imagen_webp);
            case "Duraciones inválidas":return c.getString(R.string.ui_duraciones_invalidas);
            case "Se necesitan dos fotogramas":return c.getString(R.string.ui_se_necesitan_dos_fotogramas);
            case "Paquete no importable":return c.getString(R.string.ui_paquete_no_importable);
            case "Un paquete supera 30 stickers":return c.getString(R.string.ui_un_paquete_supera_30_stickers);
        }
        if(message.startsWith("Codificando a "))return c.getString(R.string.ui_codificando_a)+message.substring("Codificando a ".length());
        if(message.startsWith("Optimizando "))return c.getString(R.string.ui_optimizando)+message.substring("Optimizando ".length());
        if(message.startsWith("Probando mayor fluidez: "))return c.getString(R.string.ui_probando_mayor_fluidez)+message.substring("Probando mayor fluidez: ".length());
        // System and third-party exception messages are not app-owned strings.
        return message;
    }
    static String accentLabel(Context c,Appearance.Accent a){
        switch(a.id){
            case "blue":return c.getString(R.string.ui_azul);
            case "teal":return c.getString(R.string.ui_turquesa);
            case "green":return c.getString(R.string.ui_verde);
            case "amber":return c.getString(R.string.ui_ambar);
            case "orange":return c.getString(R.string.ui_naranja);
            case "red":return c.getString(R.string.ui_rojo);
            case "pink":return c.getString(R.string.ui_rosa);
            case "purple":return c.getString(R.string.ui_morado);
            default:return a.label;
        }
    }
}
