package com.choza.consumochoza.controlador;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.choza.consumochoza.config.ApiAuthenticationProvider;
import com.choza.consumochoza.config.SecurityConfig;
import com.choza.consumochoza.modelo.dto.EstadoCorreoDTO;
import com.choza.consumochoza.modelo.dto.EstadoFirmaDTO;
import com.choza.consumochoza.service.ApiClientException;
import com.choza.consumochoza.service.IConfiguracionFacturacionService;
import com.choza.consumochoza.service.INegocioService;
import com.choza.consumochoza.service.IUsuarioService;

/** La pantalla de firma y correo se dibuja en cada estado y sus acciones responden bien. */
@WebMvcTest(controllers = ConfiguracionFacturacionControlador.class)
@Import({ SecurityConfig.class, com.choza.consumochoza.config.AssetVersion.class })
@WithMockUser(username = "admin", roles = "ADMIN")
class ConfiguracionFacturacionControladorTest {

    @Autowired private MockMvc mvc;
    @MockitoBean private IConfiguracionFacturacionService servicio;
    @MockitoBean private INegocioService negocioService;
    @MockitoBean private ApiAuthenticationProvider apiAuthenticationProvider;
    @MockitoBean private IUsuarioService usuarioService;

    private static EstadoFirmaDTO firma(boolean configurada, String origen, long dias, boolean vencida) {
        EstadoFirmaDTO f = new EstadoFirmaDTO();
        f.setConfigurada(configurada);
        f.setOrigen(origen);
        if ("BASE_DE_DATOS".equals(origen)) {
            f.setTitular("Juan Pérez");
            f.setValidoDesde(LocalDate.of(2026, 1, 1));
            f.setValidoHasta(LocalDate.of(2027, 1, 1));
            f.setSubidaPor("admin");
            f.setFecha(LocalDateTime.of(2026, 11, 29, 10, 0));
        }
        f.setDiasParaVencer(dias);
        f.setVencida(vencida);
        return f;
    }

    private static EstadoCorreoDTO correo(boolean configurado, String origen) {
        EstadoCorreoDTO c = new EstadoCorreoDTO();
        c.setConfigurado(configurado);
        c.setOrigen(origen);
        if ("BASE_DE_DATOS".equals(origen)) {
            c.setHost("smtp.gmail.com");
            c.setPuerto(587);
            c.setUsuario("facturas@lachoza.ec");
            c.setClaveGuardada(true);
            c.setRemitente("facturas@lachoza.ec");
        }
        return c;
    }

    @Test
    void sinNadaConfiguradoAvisaQueFaltaLaFirmaYElCorreo() throws Exception {
        when(servicio.estadoFirma()).thenReturn(firma(false, "NINGUNA", 0, false));
        when(servicio.estadoCorreo()).thenReturn(correo(false, "NINGUNA"));

        mvc.perform(get("/configuracion/facturacion"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Firma electrónica (.p12)")))
                .andExpect(content().string(containsString("Sin firma")))
                .andExpect(content().string(containsString("Sin configurar")))
                .andExpect(content().string(containsString("contraseña de aplicación")))
                .andExpect(content().string(not(containsString("Quitar la firma"))));
    }

    @Test
    void conLaFirmaCargadaMuestraElTitularLaVigenciaYNuncaLaClave() throws Exception {
        when(servicio.estadoFirma()).thenReturn(firma(true, "BASE_DE_DATOS", 400, false));
        when(servicio.estadoCorreo()).thenReturn(correo(true, "BASE_DE_DATOS"));

        mvc.perform(get("/configuracion/facturacion"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Juan Pérez")))
                .andExpect(content().string(containsString("01/01/2026 al 01/01/2027")))
                .andExpect(content().string(containsString("Vigente")))
                .andExpect(content().string(containsString("Quitar la firma")))
                .andExpect(content().string(containsString("smtp.gmail.com")))
                .andExpect(content().string(containsString("Déjala vacía para conservarla")))
                .andExpect(content().string(containsString("Configurado")));
    }

    @Test
    void unaFirmaPorVencerOVencidaSeAvisa() throws Exception {
        when(servicio.estadoCorreo()).thenReturn(correo(false, "NINGUNA"));

        when(servicio.estadoFirma()).thenReturn(firma(true, "BASE_DE_DATOS", 12, false));
        mvc.perform(get("/configuracion/facturacion"))
                .andExpect(content().string(containsString("Vence en 12 días")));

        when(servicio.estadoFirma()).thenReturn(firma(true, "BASE_DE_DATOS", -3, true));
        mvc.perform(get("/configuracion/facturacion"))
                .andExpect(content().string(containsString("Vencida")));
    }

    @Test
    void conLaFirmaDelServidorIndicaQueSeUsaEsa() throws Exception {
        when(servicio.estadoFirma()).thenReturn(firma(true, "ENTORNO", 0, false));
        when(servicio.estadoCorreo()).thenReturn(correo(true, "ENTORNO"));
        mvc.perform(get("/configuracion/facturacion"))
                .andExpect(content().string(containsString("Usando la del servidor")))
                .andExpect(content().string(containsString("Usando el del servidor")));
    }

    @Test
    void siElApiFallaLaPantallaSigueYMuestraElMensaje() throws Exception {
        when(servicio.estadoFirma()).thenThrow(new ApiClientException("El servidor no responde"));
        when(servicio.estadoCorreo()).thenThrow(new ApiClientException("El servidor no responde"));
        mvc.perform(get("/configuracion/facturacion"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("El servidor no responde")));
    }

    @Test
    void subirLaFirmaEnviaElArchivoYLaClaveAlApi() throws Exception {
        EstadoFirmaDTO guardada = firma(true, "BASE_DE_DATOS", 400, false);
        when(servicio.guardarFirma(any(), anyString(), anyString())).thenReturn(guardada);
        MockMultipartFile archivo = new MockMultipartFile("archivo", "mi-firma.p12", "application/octet-stream", new byte[] { 1, 2, 3 });

        mvc.perform(multipart("/configuracion/facturacion/firma").file(archivo).param("clave", "clave123").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/configuracion/facturacion"))
                .andExpect(flash().attributeExists("mensajeOk"));

        verify(servicio).guardarFirma(eq(new byte[] { 1, 2, 3 }), eq("mi-firma.p12"), eq("clave123"));
    }

    @Test
    void siElApiRechazaLaFirmaElMotivoLlegaAlUsuario() throws Exception {
        when(servicio.guardarFirma(any(), anyString(), anyString()))
                .thenThrow(new ApiClientException("La clave no corresponde a este archivo de firma electrónica"));
        MockMultipartFile archivo = new MockMultipartFile("archivo", "x.p12", "application/octet-stream", new byte[] { 1 });

        mvc.perform(multipart("/configuracion/facturacion/firma").file(archivo).param("clave", "mala").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensajeError", "La clave no corresponde a este archivo de firma electrónica"));
    }

    @Test
    void sinArchivoSePideElegirUno() throws Exception {
        MockMultipartFile vacio = new MockMultipartFile("archivo", "", "application/octet-stream", new byte[0]);
        mvc.perform(multipart("/configuracion/facturacion/firma").file(vacio).param("clave", "x").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensajeError", "Elige el archivo .p12 de tu firma electrónica."));
    }

    @Test
    void quitarLaFirmaYGuardarOQuitarElCorreo() throws Exception {
        mvc.perform(post("/configuracion/facturacion/firma/eliminar").with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("mensajeOk"));
        verify(servicio).eliminarFirma();

        mvc.perform(post("/configuracion/facturacion/correo").param("host", "smtp.x.com").param("puerto", "465")
                        .param("usuario", "u@x.com").param("clave", "s").param("remitente", "u@x.com").with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("mensajeOk"));
        verify(servicio).guardarCorreo("smtp.x.com", 465, "u@x.com", "s", "u@x.com");

        mvc.perform(post("/configuracion/facturacion/correo/eliminar").with(csrf()))
                .andExpect(status().is3xxRedirection());
        verify(servicio).eliminarCorreo();
    }

    @Test
    void elCorreoDePruebaAvisaSiSeEnvioOPorQueFallo() throws Exception {
        mvc.perform(post("/configuracion/facturacion/correo/probar").param("destino", "yo@correo.com").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensajeOk", "Correo de prueba enviado a yo@correo.com. Revisa la bandeja de entrada."));

        doThrow(new ApiClientException("No se pudo enviar el correo: Connection refused")).when(servicio).probarCorreo(anyString());
        mvc.perform(post("/configuracion/facturacion/correo/probar").param("destino", "yo@correo.com").with(csrf()))
                .andExpect(flash().attribute("mensajeError", "No se pudo enviar el correo: Connection refused"));
    }

    @Test
    void guardarElCorreoMuestraElErrorDelApi() throws Exception {
        when(servicio.guardarCorreo(anyString(), anyInt(), any(), any(), anyString()))
                .thenThrow(new ApiClientException("Escribe un correo remitente válido"));
        mvc.perform(post("/configuracion/facturacion/correo").param("host", "h").param("puerto", "587")
                        .param("remitente", "mal").with(csrf()))
                .andExpect(flash().attribute("mensajeError", "Escribe un correo remitente válido"));
    }
}
