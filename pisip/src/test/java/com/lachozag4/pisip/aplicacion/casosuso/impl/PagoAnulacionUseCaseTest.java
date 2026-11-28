package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.excepciones.NotFoundException;
import com.lachozag4.pisip.aplicacion.servicios.ComprobanteService;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.CajaTurno;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Mesa;
import com.lachozag4.pisip.dominio.entidades.Pago;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

/** Anular un pago: corrige un error de digitacion o desbloquea una cuenta ya cobrada. */
@ExtendWith(MockitoExtension.class)
class PagoAnulacionUseCaseTest {

    @Mock private IPagoRepositorio pagoRepositorio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private ICajaTurnoRepositorio cajaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private ComprobanteService comprobanteService;
    @Mock private IPedidoRepositorio pedidoRepositorio;
    @Mock private PedidoHistorialService historialService;

    @InjectMocks private PagoUseCaseImpl useCase;

    private static final int CAJA_ABIERTA = 5;

    private static Pago pago(int idcaja) {
        return new Pago(7, LocalDateTime.now(), 10.0, "EFECTIVO", null, "cajero", 10, idcaja);
    }

    private static Cuenta cuenta(String estado, Mesa mesa) {
        return new Cuenta(10, LocalDateTime.now(), "PAGADA".equals(estado) ? LocalDateTime.now() : null, estado, 10.0,
                mesa, null);
    }

    private static CajaTurno cajaAbierta() {
        return new CajaTurno(CAJA_ABIERTA, LocalDateTime.now(), null, 0, null, null, null,
                CajaTurno.ESTADO_ABIERTA, "cajero", null, null);
    }

    private void prepararBasico(Pago pago, Cuenta cuenta) {
        when(pagoRepositorio.buscarPorId(7)).thenReturn(Optional.of(pago));
        when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(cajaAbierta()));
        when(cuentaRepositorio.buscarPorIdParaActualizar(10)).thenReturn(Optional.of(cuenta));
        // lenient: en los casos de rechazo el pago no llega a guardarse
        org.mockito.Mockito.lenient().when(pagoRepositorio.guardar(any(Pago.class)))
                .thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void anularUnPagoParcialDeUnaCuentaAbiertaSoloMarcaElPagoComoAnulado() {
        prepararBasico(pago(CAJA_ABIERTA), cuenta(Cuenta.ESTADO_ABIERTA, null));

        var anulado = useCase.anularPago(10, 7, "  Digite mal el monto  ", "cajero");

        assertThat(anulado.isAnulado()).isTrue();
        assertThat(anulado.getMotivoAnulacion()).isEqualTo("Digite mal el monto");
        assertThat(anulado.getUsuarioAnulacion()).isEqualTo("cajero");
        assertThat(anulado.getFechaAnulacion()).isNotNull();
        verify(cuentaRepositorio, never()).actualizar(any(Cuenta.class));
    }

    @Test
    void anularElPagoDeUnaCuentaPagadaLaReabreYVuelveAOcuparLaMesa() {
        var mesa = new Mesa(3, 7, 4, true, null); // libre: se libero al cobrar
        prepararBasico(pago(CAJA_ABIERTA), cuenta(Cuenta.ESTADO_PAGADA, mesa));

        useCase.anularPago(10, 7, "Cliente pidio cambiar el pedido", "cajero");

        verify(cuentaRepositorio).actualizar(argThat(c -> c.estaAbierta() && c.getFechaCierre() == null));
        verify(mesaRepositorio).actualizar(argThat(m -> !m.getEstado())); // ocupada otra vez
    }

    @Test
    void anularElPagoDejaConstanciaEnElHistorialDeLosPedidosDeLaCuenta() {
        prepararBasico(pago(CAJA_ABIERTA), cuenta(Cuenta.ESTADO_ABIERTA, null));
        var pedido = new Pedido(20, LocalDateTime.now(), null, null, null, Pedido.ESTADO_EN_COCINA, null, null, null,
                null, null, List.of());
        when(pedidoRepositorio.listarPorCuenta(10)).thenReturn(List.of(pedido));

        useCase.anularPago(10, 7, "Error de monto", "cajero");

        verify(historialService).registrarEvento(eq(20), eq(PedidoHistorialService.ACCION_ANULAR_PAGO),
                eq(Pedido.ESTADO_EN_COCINA), eq(Pedido.ESTADO_EN_COCINA),
                eq("Pago #7 de $10.00 anulado: Error de monto"));
    }

    @Test
    void noSeReabreUnaCuentaSiLaMesaYaTieneOtraCuentaAbierta() {
        var mesa = new Mesa(3, 7, 4, false, null);
        prepararBasico(pago(CAJA_ABIERTA), cuenta(Cuenta.ESTADO_PAGADA, mesa));
        var otra = new Cuenta(99, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 5.0, mesa, null);
        when(cuentaRepositorio.buscarAbiertaPorMesa(3)).thenReturn(Optional.of(otra));

        assertThatThrownBy(() -> useCase.anularPago(10, 7, "Correccion", "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("otra cuenta abierta");

        verify(pagoRepositorio, never()).guardar(any(Pago.class)); // nada cambia si no se puede reabrir
        verify(cuentaRepositorio, never()).actualizar(any(Cuenta.class));
    }

    @Test
    void soloSeAnulanPagosDelTurnoDeCajaAbierto() {
        when(pagoRepositorio.buscarPorId(7)).thenReturn(Optional.of(pago(4))); // turno anterior, ya cerrado
        when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(cajaAbierta()));

        assertThatThrownBy(() -> useCase.anularPago(10, 7, "Error", "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("turno de caja ya cerrado");

        verify(pagoRepositorio, never()).guardar(any(Pago.class));
    }

    @Test
    void sinCajaAbiertaNoSeAnulaNada() {
        when(pagoRepositorio.buscarPorId(7)).thenReturn(Optional.of(pago(CAJA_ABIERTA)));
        when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.anularPago(10, 7, "Error", "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("caja abierta");
    }

    @Test
    void unPagoYaAnuladoNoSeAnulaDeNuevo() {
        var yaAnulado = pago(CAJA_ABIERTA).anular("admin", "Antes", LocalDateTime.now());
        when(pagoRepositorio.buscarPorId(7)).thenReturn(Optional.of(yaAnulado));

        assertThatThrownBy(() -> useCase.anularPago(10, 7, "Otra vez", "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ya está anulado");
    }

    @Test
    void elPagoDebePertenecerALaCuentaIndicada() {
        when(pagoRepositorio.buscarPorId(7)).thenReturn(Optional.of(pago(CAJA_ABIERTA))); // es de la cuenta 10

        assertThatThrownBy(() -> useCase.anularPago(11, 7, "Error", "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("no pertenece");
    }

    @Test
    void unPagoInexistenteDaNoEncontrado() {
        when(pagoRepositorio.buscarPorId(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.anularPago(10, 99, "Error", "cajero"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void elMotivoYElUsuarioSonObligatorios() {
        for (String motivo : new String[] { null, "", "  " }) {
            assertThatThrownBy(() -> useCase.anularPago(10, 7, motivo, "cajero"))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("motivo");
        }
        assertThatThrownBy(() -> useCase.anularPago(10, 7, "Error", " "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("usuario");

        verify(pagoRepositorio, never()).buscarPorId(7);
    }

    @Test
    void despuesDeAnularLaCuentaPuedeCobrarseDeNuevoConElMontoCorrecto() {
        // La cuenta reabierta vuelve a admitir pagos: registrarPago solo exige cuenta abierta y saldo pendiente.
        var cuentaReabierta = cuenta(Cuenta.ESTADO_PAGADA, null).comoAbierta();
        when(cuentaRepositorio.buscarPorIdParaActualizar(10)).thenReturn(Optional.of(cuentaReabierta));
        when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(cajaAbierta()));
        when(pagoRepositorio.totalPagadoCuenta(10)).thenReturn(0.0); // el anulado ya no suma
        when(pagoRepositorio.guardar(any(Pago.class))).thenAnswer(i -> i.getArgument(0));

        var nuevo = useCase.registrarPago(10, 10.0, "EFECTIVO", null, "cajero");

        assertThat(nuevo.isAnulado()).isFalse();
        assertThat(nuevo.getMonto()).isEqualTo(10.0);
    }

    // ───────── Reportes ─────────

    @Test
    void elReporteDelDiaNoCuentaLosPagosAnulados() {
        var reporteUseCase = new ReporteUseCaseImpl(pedidoRepositorio, pagoRepositorio);
        var vigente = new Pago(1, LocalDateTime.now(), 10.0, "EFECTIVO", null, "cajero", 10, CAJA_ABIERTA);
        var anulado = new Pago(2, LocalDateTime.now(), 5.0, "EFECTIVO", null, "cajero", 10, CAJA_ABIERTA)
                .anular("cajero", "Error", LocalDateTime.now());
        var fecha = LocalDate.now();
        when(pedidoRepositorio.listarCompletadosPorFecha(fecha)).thenReturn(List.of());
        when(pagoRepositorio.listarPorFecha(fecha)).thenReturn(List.of(vigente, anulado));

        var reporte = reporteUseCase.obtenerVentasDia(fecha);

        assertThat(reporte.totalEfectivo()).isEqualTo(10.0);
    }
}
