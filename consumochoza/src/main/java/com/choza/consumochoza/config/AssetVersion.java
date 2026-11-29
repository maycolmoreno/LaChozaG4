package com.choza.consumochoza.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Version de los recursos estaticos (CSS y JS propios) para que el navegador los vuelva a descargar solo cuando
 * cambian. Se usa en las plantillas: {@code th:href="@{/css/choza-ui.css(v=${@assetVersion.of('/css/choza-ui.css')})}"}.
 *
 * <p>La version sale de la fecha de modificacion y el tamano del archivo, asi que cambia con cada edicion sin
 * necesidad de subir un numero a mano ni de reiniciar la aplicacion.
 */
@Component("assetVersion")
public class AssetVersion {

    private static final String SIN_VERSION = "0";

    /** Version de un recurso bajo /static (por ejemplo {@code /css/choza-ui.css}); "0" si no existe. */
    public String of(String ruta) {
        if (ruta == null || ruta.isBlank()) {
            return SIN_VERSION;
        }
        String relativa = ruta.startsWith("/") ? ruta.substring(1) : ruta;
        try {
            Resource recurso = new ClassPathResource("static/" + relativa);
            if (!recurso.exists()) {
                return SIN_VERSION;
            }
            long huella = recurso.lastModified() * 31 + recurso.contentLength();
            return Long.toHexString(huella);
        } catch (Exception e) {
            return SIN_VERSION;
        }
    }
}
