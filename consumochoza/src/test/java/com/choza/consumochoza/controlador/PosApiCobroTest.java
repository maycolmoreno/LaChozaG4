package com.choza.consumochoza.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.choza.consumochoza.modelo.dto.CuentaDTO;
import com.choza.consumochoza.modelo.dto.PagoDTO;
import com.choza.consumochoza.service.ICategoriaService;
import com.choza.consumochoza.service.IClienteService;
import com.choza.consumochoza.service.ICuentaService;
import com.choza.consumochoza.service.IPagoService;
import com.choza.consumochoza.service.IPedidoService;
import com.choza.consumochoza.service.IProductoService;
import com.choza.consumochoza.service.IReporteService;

/** Cobro desde el mapa de mesas: el saldo ignora los pagos anulados y el cambio se calcula en el servidor. */
class PosApiCobroTest {

    private final ICuentaService cuentaService = mock(ICuentaService.class);
    private final IPagoService pagoService = mock(IPagoService.class);

    private final PosApiControlador controlador = new PosApiControlador(
            mock(IClienteService.class), mock(IPedidoService.class), cuentaService,
            mock(IProductoService.class), mock(IReporteService.class), mock(ICategoriaService.class), pagoService);

    private static CuentaDTO cuenta(double total, String estado) {
        CuentaDTO c = new CuentaDTO();
        c.setIdcuenta(7);
        c.setTotal(total);
        c.setEstado(estado);
        return c;
    }

    private static PagoDTO pago(double monto, boolean anulado) {
        PagoDTO p = new PagoDTO();
        p.setMonto(monto);
        p.setAnulado(anulado);
        return p;
    }

    @Test
    void elSaldoNoDescuentaLosPagosAnulados() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of(pago(4.0, false), pago(6.0, true)));

        var resp = controlador.resumenCuenta(7);

        assertThat(resp.getBody()).containsEntry("pagado", 4.0).containsEntry("saldo", 6.0);
    }

    @Test
    void cobraElSaldoEnEfectivoYCalculaElCambio() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of(pago(4.0, false)));

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "montoRecibido", "10"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).containsEntry("cobrado", 6.0).containsEntry("cambio", 4.0);
        verify(pagoService).registrarPago(eq(7), eq(6.0), eq(0.0), eq("EFECTIVO"), anyString(), anyString());
    }

    @Test
    void noCobraSiLoRecibidoNoAlcanza() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "montoRecibido", "5"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(pagoService, never()).registrarPago(org.mockito.ArgumentMatchers.anyInt(), anyDouble(), anyDouble(),
                anyString(), anyString(), anyString());
    }

    @Test
    void laTransferenciaSeRegistraEnLaPantallaDePagosPorqueNecesitaComprobante() {
        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "TRANSFERENCIA"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody().get("error").toString()).contains("comprobante");
    }

    @Test
    void unaCuentaCerradaNoSeCobra() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "PAGADA"));

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ───────── Division de la cuenta y propina ─────────

    @Test
    void cobraSoloUnaParteDeLaCuentaYDejaElRestoPendiente() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "monto", 3.34, "parte", "1/3"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).containsEntry("cobrado", 3.34).containsEntry("saldoRestante", 6.66);
        verify(pagoService).registrarPago(eq(7), eq(3.34), eq(0.0), eq("EFECTIVO"),
                org.mockito.ArgumentMatchers.contains("PARTE 1/3"), anyString());
    }

    @Test
    void laPropinaVaAparteDelSaldoYElCambioLaIncluye() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(6.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());

        var resp = controlador.cobrarCuenta(7,
                Map.of("metodo", "EFECTIVO", "propina", 0.6, "montoRecibido", "10"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        // 6.00 de cuenta + 0.60 de propina = 6.60 a recibir; con 10.00 el cambio es 3.40
        assertThat(resp.getBody()).containsEntry("cobrado", 6.0).containsEntry("propina", 0.6)
                .containsEntry("cambio", 3.4).containsEntry("saldoRestante", 0.0);
        verify(pagoService).registrarPago(eq(7), eq(6.0), eq(0.6), eq("EFECTIVO"),
                org.mockito.ArgumentMatchers.contains("PROPINA: 0.60"), anyString());
    }

    @Test
    void noCobraSiLoRecibidoNoCubreLaCuentaMasLaPropina() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(6.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());

        var resp = controlador.cobrarCuenta(7,
                Map.of("metodo", "EFECTIVO", "propina", 1.0, "montoRecibido", "6.50"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(pagoService, never()).registrarPago(org.mockito.ArgumentMatchers.anyInt(), anyDouble(), anyDouble(),
                anyString(), anyString(), anyString());
    }

    @Test
    void noCobraMasQueElSaldoNiUnaPropinaNegativa() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of(pago(4.0, false)));

        assertThat(controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "monto", 7.0)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST); // saldo real: 6.00
        assertThat(controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "propina", -1.0)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ───────── Division por productos ─────────

    private static com.choza.consumochoza.modelo.dto.ItemPendienteDTO linea(int id, String producto, int pendiente,
            double precio) {
        var i = new com.choza.consumochoza.modelo.dto.ItemPendienteDTO();
        i.setIddetalle(id);
        i.setProducto(producto);
        i.setCantidad(pendiente);
        i.setPendiente(pendiente);
        i.setPrecioUnitario(precio);
        return i;
    }

    @Test
    void cobraSoloLosProductosElegidosYElMontoLoCalculaElServidor() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(13.5, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());
        when(pagoService.listarItemsPendientes(7)).thenReturn(List.of(linea(101, "Seco", 2, 6.0), linea(102, "Cola", 3, 0.5)));

        // un comensal: 1 seco y 2 colas = 7.00 (el monto que mande el navegador se ignora)
        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "monto", 999.0, "items", List.of(
                Map.of("iddetalle", 101, "cantidad", 1), Map.of("iddetalle", 102, "cantidad", 2))));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).containsEntry("cobrado", 7.0).containsEntry("saldoRestante", 6.5);
        verify(pagoService).registrarPagoPorItems(eq(7), org.mockito.ArgumentMatchers.anyList(), eq(7.0), eq(0.0),
                eq("EFECTIVO"), org.mockito.ArgumentMatchers.contains("ITEMS: 1x Seco, 2x Cola"), anyString());
    }

    @Test
    void noCobraMasUnidadesDeLasQueQuedanPorPagar() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(13.5, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());
        when(pagoService.listarItemsPendientes(7)).thenReturn(List.of(linea(101, "Seco", 1, 6.0)));

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "items",
                List.of(Map.of("iddetalle", 101, "cantidad", 2))));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody().get("error").toString()).contains("solo quedan 1");
        verify(pagoService, never()).registrarPagoPorItems(anyInt(), org.mockito.ArgumentMatchers.anyList(),
                anyDouble(), anyDouble(), anyString(), anyString(), anyString());
    }

    @Test
    void unProductoQueNoEsDeLaCuentaSeRechaza() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(13.5, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());
        when(pagoService.listarItemsPendientes(7)).thenReturn(List.of(linea(101, "Seco", 1, 6.0)));

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "items",
                List.of(Map.of("iddetalle", 555, "cantidad", 1))));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resp.getBody().get("error").toString()).contains("no pertenece");
    }
}
