package com.lachozag4.pisip.infraestructura.configuracion;

import com.dropbox.core.DbxRequestConfig;
import com.dropbox.core.oauth.DbxCredential;
import com.dropbox.core.v2.DbxClientV2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración Spring para el cliente de Dropbox.
 * <p>
 * Propiedades requeridas en {@code application.properties}:
 * <pre>
 *   dropbox.app-key=tu_app_key
 *   dropbox.app-secret=tu_app_secret
 *   dropbox.refresh-token=tu_refresh_token
 *   dropbox.folder-root=/LaChoza/Comprobantes
 * </pre>
 *
 * <p><strong>Nota de seguridad:</strong> Las credenciales deben inyectarse
 * mediante variables de entorno, nunca hardcodeadas en el código fuente ni en repositorios.
 */
@lombok.extern.slf4j.Slf4j
@Configuration
public class DropboxConfig {

     @Value("${dropbox.app-key}")
     private String appKey;

     @Value("${dropbox.app-secret}")
     private String appSecret;

     @Value("${dropbox.refresh-token}")
     private String refreshToken;

    /**
     * Crea el cliente Dropbox v2 como bean singleton de Spring.
     * Se utiliza un identificador de aplicación descriptivo para trazabilidad
     * en los logs de la API de Dropbox.
     */
    @Bean
    public DbxClientV2 dbxClientV2() {
        DbxRequestConfig config = DbxRequestConfig
                .newBuilder("LaChoza-POS/1.0")
                .build();

        if (!estaConfigurado()) {
            // Dropbox es opcional: sin credenciales el sistema arranca igual y solo falla (con un mensaje claro)
            // lo que necesite Dropbox, como guardar el comprobante de una transferencia.
            log.warn("[Dropbox] No esta configurado (DROPBOX_APP_KEY, DROPBOX_APP_SECRET y DROPBOX_REFRESH_TOKEN): "
                    + "los comprobantes de transferencia no se guardaran en Dropbox.");
            return new DbxClientV2(config, new DbxCredential("", -1L, null, null, null));
        }

        // El token de acceso se renueva solo en el primer uso (expiresAt = -1): no se llama a Dropbox al arrancar.
        return new DbxClientV2(config, new DbxCredential("", -1L, refreshToken.trim(), appKey.trim(), appSecret.trim()));
    }

    private boolean estaConfigurado() {
        return appKey != null && !appKey.isBlank()
                && appSecret != null && !appSecret.isBlank()
                && refreshToken != null && !refreshToken.isBlank();
    }
}
