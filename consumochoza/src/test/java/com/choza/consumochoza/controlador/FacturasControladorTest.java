package com.choza.consumochoza.controlador;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.choza.consumochoza.config.ApiAuthenticationProvider;
import com.choza.consumochoza.config.SecurityConfig;
import com.choza.consumochoza.modelo.dto.FacturaDTO;
import com.choza.consumochoza.service.IFacturaService;
import com.choza.consumochoza.service.INegocioService;
import com.choza.consumochoza.service.IUsuarioService;

/** Las pantallas de facturas se dibujan completas con datos de ejemplo (listado, factura imprimible y XML). */
@WebMvcTest(controllers = FacturasControlador.class)
@Import({ SecurityConfig.class, com.choza.consumochoza.config.AssetVersion.class })
@WithMockUser(username = "cajero", roles = "CAJERO")
class FacturasControladorTest {

    private static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><factura id=\"comprobante\" version=\"1.1.0\">"
            + "<infoTributaria><ambiente>1</ambiente><tipoEmision>1</tipoEmision><razonSocial>La Choza SA</razonSocial>"
            + "<nombreComercial>La Choza</nombreComercial><ruc>1105750077001</ruc>"
            + "<claveAcceso>2110201101179214673900110020010000000011234567813</claveAcceso><codDoc>01</codDoc>"
            + "<estab>001</estab><ptoEmi>001</ptoEmi><secuencial>000000007</secuencial><dirMatriz>Calle 1</dirMatriz>"
            + "<contribuyenteRimpe>CONTRIBUYENTE RÉGIMEN RIMPE</contribuyenteRimpe></infoTributaria>"
            + "<infoFactura><fechaEmision>29/11/2026</fechaEmision><razonSocialComprador>CONSUMIDOR FINAL</razonSocialComprador>"
            + "<identificacionComprador>9999999999999</identificacionComprador><totalSinImpuestos>3.48</totalSinImpuestos>"
            + "<totalConImpuestos><totalImpuesto><codigo>2</codigo><codigoPorcentaje>4</codigoPorcentaje>"
            + "<baseImponible>3.48</baseImponible><valor>0.52</valor></totalImpuesto></totalConImpuestos>"
            + "<importeTotal>4.00</importeTotal><pagos><pago><formaPago>01</formaPago><total>4.00</total></pago></pagos></infoFactura>"
            + "<detalles><detalle><codigoPrincipal>P1</codigoPrincipal><descripcion>Cono &amp; helado</descripcion>"
            + "<cantidad>2</cantidad><precioUnitario>1.304348</precioUnitario><descuento>0.00</descuento>"
            + "<precioTotalSinImpuesto>2.61</precioTotalSinImpuesto></detalle></detalles></factura>";

    @Autowired private MockMvc mvc;
    @MockitoBean private IFacturaService facturaService;
    @MockitoBean private INegocioService negocioService;
    @MockitoBean private com.choza.consumochoza.service.IConfiguracionFacturacionService configuracionFacturacionService;
    @MockitoBean private ApiAuthenticationProvider apiAuthenticationProvider;
    @MockitoBean private IUsuarioService usuarioService;

    private static FacturaDTO factura(int id, String estado, String autorizacion) {
        FacturaDTO f = new FacturaDTO();
        f.setIdfactura(id);
        f.setIdcuenta(10);
        f.setNumero("001-001-00000000" + id);
        f.setClaveAcceso("2110201101179214673900110020010000000011234567813");
        f.setEstado(estado);
        f.setAmbiente(1);
        f.setFechaEmision(LocalDateTime.of(2026, 11, 29, 15, 30));
        f.setIdentificacion("9999999999999");
        f.setRazonSocial("CONSUMIDOR FINAL");
        f.setSubtotal(3.48);
        f.setIva(0.52);
        f.setTotal(4.00);
        f.setNumeroAutorizacion(autorizacion);
        f.setFechaAutorizacion(autorizacion != null ? LocalDateTime.of(2026, 11, 29, 15, 31) : null);
        return f;
    }

    @Test
    void elListadoMuestraCadaFacturaConSuEstadoYElReintentoSoloDondeCorresponde() throws Exception {
        when(facturaService.listar(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                factura(1, "AUTORIZADA", "2110201101179214673900110020010000000011234567813"),
                factura(2, "ERROR", null)));

        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Facturas electrónicas")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("001-001-000000001")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Autorizada")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sin enviar")))
                // el aviso de modo pruebas sale cuando no hay ajustes (ambiente 1 por defecto)
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Modo pruebas")))
                // un solo boton Reintentar: el de la factura en ERROR
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/facturas/2/reintentar")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("/facturas/1/reintentar"))));
    }

    @Test
    void elListadoMuestraSiLaFacturaSeEnvioPorCorreoOSiFallo() throws Exception {
        FacturaDTO enviada = factura(1, "AUTORIZADA", "2110201101179214673900110020010000000011234567813");
        enviada.setEmail("juan@correo.com");
        enviada.setCorreoEnviado(LocalDateTime.of(2026, 11, 29, 15, 40));
        FacturaDTO fallida = factura(3, "AUTORIZADA", "2110201101179214673900110020010000000011234567813");
        fallida.setEmail("ana@correo.com");
        fallida.setCorreoError("550 buzón no existe");
        when(facturaService.listar(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(enviada, fallida));

        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Enviada a juan@correo.com")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("550 buzón no existe")))
                // PDF y correo solo en facturas autorizadas
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/facturas/1/pdf")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("abrirCorreo(")));
    }

    @Test
    void unaFacturaSinAutorizarNoOfreceEnviarPorCorreo() throws Exception {
        when(facturaService.listar(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(factura(2, "ERROR", null)));
        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("/facturas/2/pdf"))));
    }

    @Test
    void enviarPorCorreoVuelveAlListadoYAvisa() throws Exception {
        FacturaDTO f = factura(1, "AUTORIZADA", "x");
        f.setEmail("juan@correo.com");
        when(facturaService.enviarCorreo(1, "juan@correo.com")).thenReturn(f);
        mvc.perform(post("/facturas/1/correo").param("correo", "juan@correo.com").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/facturas?fecha=2026-11-29"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .flash().attribute("mensajeOk", "Factura 001-001-000000001 enviada a juan@correo.com."));
    }

    @Test
    void siElCorreoFallaSeMuestraElMotivo() throws Exception {
        when(facturaService.enviarCorreo(anyInt(), org.mockito.ArgumentMatchers.any()))
                .thenThrow(new com.choza.consumochoza.service.ApiClientException("Falta configurar el correo en el servidor"));
        when(facturaService.obtener(1)).thenReturn(factura(1, "AUTORIZADA", "x"));
        mvc.perform(post("/facturas/1/correo").param("correo", "a@b.com").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .flash().attribute("mensajeError", "Falta configurar el correo en el servidor"));
    }

    @Test
    void elPdfSeEntregaComoPdf() throws Exception {
        when(facturaService.obtener(1)).thenReturn(factura(1, "AUTORIZADA", "x"));
        when(facturaService.pdf(1)).thenReturn("%PDF-prueba".getBytes());
        mvc.perform(get("/facturas/1/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("application/pdf")))
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("factura-001-001-000000001.pdf")))
                .andExpect(content().bytes("%PDF-prueba".getBytes()));
    }

    @Test
    void elListadoVacioExplicaQueNoHayFacturas() throws Exception {
        when(facturaService.listar(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No hay facturas emitidas")));
    }

    @Test
    void siElApiFallaElListadoMuestraElMensaje() throws Exception {
        when(facturaService.listar(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new com.choza.consumochoza.service.ApiClientException("El servidor no responde"));
        mvc.perform(get("/facturas"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("El servidor no responde")));
    }

    @Test
    void laFacturaImprimibleTraeLosDatosDelXml() throws Exception {
        when(facturaService.obtener(1)).thenReturn(factura(1, "AUTORIZADA", "2110201101179214673900110020010000000011234567813"));
        when(facturaService.xml(1)).thenReturn(XML);

        mvc.perform(get("/facturas/1/ride"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("FACTURA No.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("001-001-000000007")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("R.U.C.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("1105750077001")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("CONTRIBUYENTE RÉGIMEN RIMPE")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Cono &amp; helado")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SUBTOTAL 15%")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SIN UTILIZACIÓN DEL SISTEMA FINANCIERO")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PRUEBAS")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "2110201101179214673900110020010000000011234567813")));
    }

    @Test
    void unaFacturaSinAutorizarDiceQueEstaPendiente() throws Exception {
        when(facturaService.obtener(2)).thenReturn(factura(2, "ERROR", null));
        when(facturaService.xml(2)).thenReturn(XML);
        mvc.perform(get("/facturas/2/ride"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PENDIENTE DE AUTORIZACIÓN")));
    }

    @Test
    void siLaFacturaNoExisteVuelveAlListadoConElMensaje() throws Exception {
        when(facturaService.obtener(anyInt()))
                .thenThrow(new com.choza.consumochoza.service.ApiClientException("Factura no encontrada"));
        mvc.perform(get("/facturas/99/ride")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/facturas"));
    }

    @Test
    void elXmlSeDescargaComoArchivo() throws Exception {
        when(facturaService.obtener(1)).thenReturn(factura(1, "AUTORIZADA", "x"));
        when(facturaService.xml(1)).thenReturn(XML);
        mvc.perform(get("/facturas/1/xml"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("factura-001-001-000000001.xml")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<factura id=\"comprobante\"")));
    }

    @Test
    void reintentarVuelveAlListadoDeLaFechaDeLaFactura() throws Exception {
        when(facturaService.reintentar(2)).thenReturn(factura(2, "AUTORIZADA", "2110201101179214673900110020010000000011234567813"));
        mvc.perform(post("/facturas/2/reintentar").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/facturas?fecha=2026-11-29"));
    }
}
