package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.servicios.ComprobanteService;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.CajaTurno;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Pago;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

/** La propina es voluntaria: se registra con el pago, no reduce el saldo de la cuenta y entra en la caja. */
@ExtendWith(MockitoExtension.class)
class PropinaUseCaseTest {

    @Mock private IPagoRepositorio pagoRepositorio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private ICajaTurnoRepositorio cajaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private ComprobanteService comprobanteService;
    @Mock private IPedidoRepositorio pedidoRepositorio;
    @Mock private PedidoHistorialService historialService;

    @InjectMocks private PagoUseCaseImpl pagos;

    private void cuentaAbiertaDe20() {
        var cuenta = new Cuenta(10, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 20.0, null, null);
        var caja = new CajaTurno(5, LocalDateTime.now(), null, 0, null, null, null,
                CajaTurno.ESTADO_ABIERTA, "cajero", null, null);
        when(cuentaRepositorio.buscarPorIdParaActualizar(10)).thenReturn(Optional.of(cuenta));
        when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(caja));
        when(pagoRepositorio.totalPagadoCuenta(10)).thenReturn(0.0);
        when(pagoRepositorio.guardar(any(Pago.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void laPropinaSeGuardaConElPagoYNoImpideCerrarLaCuentaConElMontoExacto() {
        cuentaAbiertaDe20();

        var pago = pagos.registrarPago(10, 20.0, 2.0, "EFECTIVO", null, "cajero");

        assertThat(pago.getMonto()).isEqualTo(20.0);
        assertThat(pago.getPropina()).isEqualTo(2.0);
        // el monto cubre el total: la cuenta se cierra aunque la propina sea aparte
        verify(cuentaRepositorio).actualizar(org.mockito.ArgumentMatchers.argThat(
                c -> Cuenta.ESTADO_PAGADA.equals(c.getEstado())));
    }

    @Test
    void sinPropinaElPagoQuedaEnCero() {
        cuentaAbiertaDe20();

        var pago = pagos.registrarPago(10, 10.0, "EFECTIVO", null, "cajero");

        assertThat(pago.getPropina()).isZero();
    }

    @Test
    void laPropinaNoPuedeSerNegativa() {
        assertThatThrownBy(() -> pagos.registrarPago(10, 10.0, -1.0, "EFECTIVO", null, "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("propina");

        verify(pagoRepositorio, never()).guardar(any(Pago.class));
    }

    @Test
    void unPagoAnuladoConservaSuPropina() {
        var pago = new Pago(1, LocalDateTime.now(), 10.0, "EFECTIVO", null, "cajero", 10, 5, 1.5);

        var anulado = pago.anular("admin", "error de monto", LocalDateTime.now());

        assertThat(anulado.isAnulado()).isTrue();
        assertThat(anulado.getPropina()).isEqualTo(1.5);
    }
}
