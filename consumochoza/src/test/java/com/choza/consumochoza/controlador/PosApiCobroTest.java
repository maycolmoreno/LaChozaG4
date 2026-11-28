package com.choza.consumochoza.controlador;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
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
        verify(pagoService).registrarPago(eq(7), eq(6.0), eq("EFECTIVO"), anyString(), anyString());
    }

    @Test
    void noCobraSiLoRecibidoNoAlcanza() {
        when(cuentaService.obtenerPorId(7)).thenReturn(cuenta(10.0, "ABIERTA"));
        when(pagoService.listarPorCuenta(7)).thenReturn(List.of());

        var resp = controlador.cobrarCuenta(7, Map.of("metodo", "EFECTIVO", "montoRecibido", "5"));

        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(pagoService, never()).registrarPago(org.mockito.ArgumentMatchers.anyInt(), anyDouble(), anyString(),
                anyString(), anyString());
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
}
