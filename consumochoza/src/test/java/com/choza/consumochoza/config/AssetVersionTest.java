package com.choza.consumochoza.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/** La version de un recurso cambia cuando cambia el archivo y es estable mientras no cambie. */
class AssetVersionTest {

    private final AssetVersion version = new AssetVersion();

    @Test
    void unRecursoExistenteTieneVersionEstable() {
        String a = version.of("/css/choza-ui.css");
        String b = version.of("css/choza-ui.css"); // con o sin barra inicial

        assertThat(a).isNotEqualTo("0").isNotBlank();
        assertThat(b).isEqualTo(a);
    }

    @Test
    void unRecursoInexistenteDevuelveCero() {
        assertThat(version.of("/css/no-existe.css")).isEqualTo("0");
        assertThat(version.of("")).isEqualTo("0");
        assertThat(version.of(null)).isEqualTo("0");
    }

    @Test
    void lasHojasDelDisenoNuevoTienenVersionPropia() {
        assertThat(version.of("/css/choza-ui.css")).isNotEqualTo("0");
        assertThat(version.of("/css/choza-operacion.css")).isNotEqualTo("0");
        assertThat(version.of("/css/custom-modern.css")).isNotEqualTo("0");
    }

    @Test
    void lasPlantillasBaseUsanLaVersionEnTodasLasHojasPropias() throws Exception {
        Path master = Path.of("src/main/resources/templates/Masterplantilla/Master.html");
        String html = Files.readString(master);

        for (String hoja : new String[] { "custom-modern.css", "choza-ui.css", "choza-operacion.css" }) {
            assertThat(html).as("Master.html debe versionar %s", hoja)
                    .contains("@assetVersion.of('/css/" + hoja + "')");
        }
    }
}
