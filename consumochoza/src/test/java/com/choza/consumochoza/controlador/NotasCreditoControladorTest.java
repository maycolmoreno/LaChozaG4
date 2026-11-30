package com.choza.consumochoza.controlador;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.choza.consumochoza.config.ApiAuthenticationProvider;
import com.choza.consumochoza.config.SecurityConfig;
import com.choza.consumochoza.modelo.dto.LineaNotaCreditoDTO;
import com.choza.consumochoza.modelo.dto.NotaCreditoDTO;
import com.choza.consumochoza.service.ApiClientException;
import com.choza.consumochoza.service.IFacturaService;
import com.choza.consumochoza.service.INegocioService;
import com.choza.consumochoza.service.INotaCreditoService;
import com.choza.consumochoza.service.IUsuarioService;

/** Las pantallas de notas de credito se dibujan con datos de ejemplo y las acciones responden bien. */
@WebMvcTest(controllers = { NotasCreditoControlador.class, NotasCreditoApiControlador.class, FacturasControlador.class })
@Import({ SecurityConfig.class, com.choza.consumochoza.config.AssetVersion.class })
@WithMockUser(username = "cajero", roles = "CAJERO")
class NotasCreditoControladorTest {

    @Autowired private MockMvc mvc;
    @MockitoBean private INotaCreditoService notaCreditoService;
    @MockitoBean private IFacturaService facturaService;
    @MockitoBean private INegocioService negocioService;
    @MockitoBean private com.choza.consumochoza.service.IConfiguracionFacturacionService configuracionFacturacionService;
    @MockitoBean private ApiAuthenticationProvider apiAuthenticationProvider;
    @MockitoBean private IUsuarioService usuarioService;

    private static NotaCreditoDTO nota(int id, String estado) {
        NotaCreditoDTO n = new NotaCreditoDTO();
        n.setIdnota(id);
        n.setIdfactura(5);
        n.setNumeroFactura("001-001-000000007");
        n.setNumero("001-001-00000000" + id);
        n.setEstado(estado);
        n.setAmbiente(1);
        n.setFechaEmision(LocalDateTime.of(2026, 11, 30, 9, 0));
        n.setMotivo("Devolución de productos");
        n.setSubtotal(2.61);
        n.setIva(0.39);
        n.setTotal(3.00);
        n.setNumeroAutorizacion("AUTORIZADA".equals(estado) ? "2911202604110575007700110010010000000031234567812" : null);
        return n;
    }

    private static LineaNotaCreditoDTO linea(int indice, String desc, int cant, int ya, int disp, double precio) {
        LineaNotaCreditoDTO l = new LineaNotaCreditoDTO();
        l.setIndice(indice);
        l.setDescripcion(desc);
        l.setCantidad(cant);
        l.setAcreditado(ya);
        l.setDisponible(disp);
        l.setPrecioConIva(precio);
        return l;
    }

    @Test
    void elListadoMuestraLasNotasConSuEstadoYLaFacturaQueAcreditan() throws Exception {
        NotaCreditoDTO enviada = nota(1, "AUTORIZADA");
        enviada.setCorreoEnviado(LocalDateTime.of(2026, 11, 30, 9, 10));
        when(notaCreditoService.listar(any())).thenReturn(List.of(enviada, nota(2, "ERROR"), nota(3, "RECHAZADA")));

        mvc.perform(get("/notas-credito"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Notas de crédito")))
                .andExpect(content().string(containsString("001-001-000000001")))
                .andExpect(content().string(containsString("001-001-000000007")))
                .andExpect(content().string(containsString("Devolución de productos")))
                .andExpect(content().string(containsString("Autorizada")))
                .andExpect(content().string(containsString("Sin enviar")))
                .andExpect(content().string(containsString("Rechazada")))
                .andExpect(content().string(containsString("Modo pruebas")))
                // PDF y correo solo en la autorizada; reintento solo en la que no llego al SRI
                .andExpect(content().string(containsString("/notas-credito/1/pdf")))
                .andExpect(content().string(not(containsString("/notas-credito/2/pdf"))))
                .andExpect(content().string(containsString("/notas-credito/2/reintentar")))
                .andExpect(content().string(not(containsString("/notas-credito/3/reintentar"))));
    }

    @Test
    void elListadoVacioExplicaQueNoHayNotas() throws Exception {
        when(notaCreditoService.listar(any())).thenReturn(List.of());
        mvc.perform(get("/notas-credito"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No hay notas de crédito emitidas")));
    }

    @Test
    void siElApiFallaElListadoMuestraElMensaje() throws Exception {
        when(notaCreditoService.listar(any())).thenThrow(new ApiClientException("El servidor no responde"));
        mvc.perform(get("/notas-credito"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("El servidor no responde")));
    }

    @Test
    void elPdfYElXmlSeEntreganComoArchivos() throws Exception {
        when(notaCreditoService.obtener(1)).thenReturn(nota(1, "AUTORIZADA"));
        when(notaCreditoService.pdf(1)).thenReturn("%PDF-nc".getBytes());
        when(notaCreditoService.xml(1)).thenReturn("<notaCredito id=\"comprobante\"/>");

        mvc.perform(get("/notas-credito/1/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/pdf")))
                .andExpect(header().string("Content-Disposition", containsString("nota-credito-001-001-000000001.pdf")))
                .andExpect(content().bytes("%PDF-nc".getBytes()));
        mvc.perform(get("/notas-credito/1/xml"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("nota-credito-001-001-000000001.xml")))
                .andExpect(content().string(containsString("<notaCredito")));
    }

    @Test
    void reintentarYEnviarCorreoVuelvenAlListadoDeLaFechaDeLaNota() throws Exception {
        when(notaCreditoService.reintentar(2)).thenReturn(nota(2, "AUTORIZADA"));
        mvc.perform(post("/notas-credito/2/reintentar").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/notas-credito?fecha=2026-11-30"))
                .andExpect(flash().attribute("mensajeOk", "La nota de crédito 001-001-000000002 quedó autorizada por el SRI."));

        when(notaCreditoService.enviarCorreo(1, "juan@correo.com")).thenReturn(nota(1, "AUTORIZADA"));
        mvc.perform(post("/notas-credito/1/correo").param("correo", "juan@correo.com").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/notas-credito?fecha=2026-11-30"))
                .andExpect(flash().attribute("mensajeOk",
                        "Nota de crédito 001-001-000000001 enviada por correo a juan@correo.com."));
    }

    @Test
    void siElCorreoFallaSeMuestraElMotivo() throws Exception {
        when(notaCreditoService.enviarCorreo(anyInt(), any()))
                .thenThrow(new ApiClientException("Falta configurar el correo en el servidor"));
        when(notaCreditoService.obtener(1)).thenReturn(nota(1, "AUTORIZADA"));
        mvc.perform(post("/notas-credito/1/correo").param("correo", "a@b.com").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensajeError", "Falta configurar el correo en el servidor"));
    }

    // ───────────── JSON que usa la ventana de la pantalla de Facturas ─────────────

    @Test
    void lasLineasDeLaFacturaSeEntreganParaElegirQueAcreditar() throws Exception {
        when(notaCreditoService.lineas(5)).thenReturn(List.of(linea(1, "Cono", 3, 2, 1, 1.50), linea(2, "Helado", 2, 0, 2, 2.35)));
        mvc.perform(get("/api/facturas/5/lineas-nc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].descripcion").value("Cono"))
                .andExpect(jsonPath("$[0].disponible").value(1))
                .andExpect(jsonPath("$[1].precioConIva").value(2.35));
    }

    @Test
    void siNoSePuedenCargarLasLineasDaUnError() throws Exception {
        when(notaCreditoService.lineas(anyInt())).thenThrow(new ApiClientException("Solo se puede acreditar una factura autorizada"));
        mvc.perform(get("/api/facturas/5/lineas-nc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Solo se puede acreditar una factura autorizada"));
    }

    @Test
    void emitirEnviaElMotivoYLasLineasElegidas() throws Exception {
        NotaCreditoDTO n = nota(1, "AUTORIZADA");
        n.setCorreoEnviado(LocalDateTime.of(2026, 11, 30, 9, 10));
        when(notaCreditoService.emitir(anyInt(), anyString(), anyList())).thenReturn(n);

        mvc.perform(post("/api/facturas/5/nota-credito").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Devolución de productos\",\"items\":[{\"linea\":1,\"cantidad\":2}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("001-001-000000001"))
                .andExpect(jsonPath("$.estado").value("AUTORIZADA"))
                .andExpect(jsonPath("$.total").value(3.0))
                .andExpect(jsonPath("$.correoEnviado").value(true));

        org.mockito.Mockito.verify(notaCreditoService).emitir(5, "Devolución de productos",
                List.of(java.util.Map.of("linea", 1, "cantidad", 2)));
    }

    @Test
    void emitirSinItemsAcreditaTodo() throws Exception {
        when(notaCreditoService.emitir(anyInt(), anyString(), anyList())).thenReturn(nota(1, "AUTORIZADA"));
        mvc.perform(post("/api/facturas/5/nota-credito").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Anulación de la venta\",\"items\":[]}"))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(notaCreditoService).emitir(5, "Anulación de la venta", List.of());
    }

    @Test
    void siElApiRechazaLaEmisionElMensajeLlegaTalCual() throws Exception {
        when(notaCreditoService.emitir(anyInt(), anyString(), anyList()))
                .thenThrow(new ApiClientException("Esta factura ya fue acreditada por completo"));
        mvc.perform(post("/api/facturas/5/nota-credito").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"x\",\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Esta factura ya fue acreditada por completo"));
    }

    @Test
    void aConsumidorFinalNoSeOfreceLaNotaDeCredito() throws Exception {
        var consumidorFinal = new com.choza.consumochoza.modelo.dto.FacturaDTO();
        consumidorFinal.setIdfactura(7);
        consumidorFinal.setNumero("001-001-000000007");
        consumidorFinal.setEstado("AUTORIZADA");
        consumidorFinal.setIdentificacion("9999999999999");
        consumidorFinal.setFechaEmision(LocalDateTime.of(2026, 11, 29, 15, 30));
        var conCedula = new com.choza.consumochoza.modelo.dto.FacturaDTO();
        conCedula.setIdfactura(8);
        conCedula.setNumero("001-001-000000008");
        conCedula.setEstado("AUTORIZADA");
        conCedula.setIdentificacion("1710034065");
        conCedula.setFechaEmision(LocalDateTime.of(2026, 11, 29, 15, 31));
        when(facturaService.listar(any())).thenReturn(List.of(consumidorFinal, conCedula));

        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                // la factura a consumidor final conserva PDF y correo, pero solo la de la cedula ofrece la nota de credito
                .andExpect(result -> org.assertj.core.api.Assertions.assertThat(
                        result.getResponse().getContentAsString().split("onclick=\"abrirNotaCredito\\(", -1).length - 1)
                        .isEqualTo(1))
                .andExpect(content().string(containsString("/facturas/7/pdf")));
    }

    @Test
    void laListaDeFacturasOfreceLaNotaDeCreditoSoloEnLasAutorizadas() throws Exception {
        var autorizada = new com.choza.consumochoza.modelo.dto.FacturaDTO();
        autorizada.setIdfactura(1);
        autorizada.setNumero("001-001-000000001");
        autorizada.setEstado("AUTORIZADA");
        autorizada.setFechaEmision(LocalDateTime.of(2026, 11, 29, 15, 30));
        var conError = new com.choza.consumochoza.modelo.dto.FacturaDTO();
        conError.setIdfactura(2);
        conError.setNumero("001-001-000000002");
        conError.setEstado("ERROR");
        conError.setFechaEmision(LocalDateTime.of(2026, 11, 29, 15, 35));
        when(facturaService.listar(any())).thenReturn(List.of(autorizada, conError));

        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("abrirNotaCredito(")))
                .andExpect(content().string(containsString("notaCreditoModal")));
    }
}
