package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.ItemPagoSolicitado;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.servicios.ComprobanteService;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.CajaTurno;
import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Pago;
import com.lachozag4.pisip.dominio.entidades.PagoItem;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoItemRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

/** Division de la cuenta por productos: cada comensal paga solo las unidades que consumio. */
@ExtendWith(MockitoExtension.class)
class PagoPorProductosUseCaseTest {

    private static final Categoria PLATOS = new Categoria(2, "Platos", "Cocina", true);

    @Mock private IPagoRepositorio pagoRepositorio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private ICajaTurnoRepositorio cajaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private ComprobanteService comprobanteService;
    @Mock private IPedidoRepositorio pedidoRepositorio;
    @Mock private PedidoHistorialService historialService;
    @Mock private IPagoItemRepositorio pagoItemRepositorio;

    @InjectMocks private PagoUseCaseImpl useCase;

    /** Cuenta de $13.50: 2 secos de $6.00 (linea 1) y 3 colas de $0.50 (linea 2). */
    @BeforeEach
    void cuentaConDosLineas() {
        var seco = new Producto(1, "Seco", 6.0, 10, "", null, null, true, PLATOS);
        var cola = new Producto(2, "Cola", 0.5, 10, "", null, null, true, PLATOS);
        var detalles = List.of(
                new PedidoDetalle(101, seco, null, 2, 6.0),
                new PedidoDetalle(102, cola, null, 3, 0.5));
        var pedido = new Pedido(7, LocalDateTime.now(), null, null, null, Pedido.ESTADO_COMPLETADO, null, null, null,
                null, null, detalles);
        var cuenta = new Cuenta(10, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 13.5, null, null);
        var caja = new CajaTurno(5, LocalDateTime.now(), null, 0, null, null, null, CajaTurno.ESTADO_ABIERTA,
                "cajero", null, null);

        lenient().when(cuentaRepositorio.buscarPorId(10)).thenReturn(Optional.of(cuenta));
        lenient().when(cuentaRepositorio.buscarPorIdParaActualizar(10)).thenReturn(Optional.of(cuenta));
        lenient().when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(caja));
        lenient().when(pedidoRepositorio.listarPorCuenta(10)).thenReturn(List.of(pedido));
        lenient().when(pagoRepositorio.totalPagadoCuenta(10)).thenReturn(0.0);
        lenient().when(pagoRepositorio.guardar(any(Pago.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void listaCadaLineaConSusUnidadesPendientes() {
        when(pagoItemRepositorio.cantidadPagadaDetalle(101)).thenReturn(1);
        when(pagoItemRepositorio.cantidadPagadaDetalle(102)).thenReturn(0);

        var items = useCase.listarItemsPendientes(10);

        assertThat(items).hasSize(2);
        assertThat(items.get(0).producto()).isEqualTo("Seco");
        assertThat(items.get(0).pendiente()).isEqualTo(1); // 2 pedidos, 1 ya pagado
        assertThat(items.get(1).pendiente()).isEqualTo(3);
    }

    @Test
    void elMontoEsLaSumaDeLasUnidadesElegidasYSeGuardanLosItems() {
        // un comensal: 1 seco y 2 colas = 6.00 + 1.00
        var pago = useCase.registrarPagoPorItems(10,
                List.of(new ItemPagoSolicitado(101, 1), new ItemPagoSolicitado(102, 2)),
                0.0, "EFECTIVO", null, "cajero");

        assertThat(pago.getMonto()).isEqualTo(7.0);
        assertThat(pago.getReferencia()).contains("1x Seco").contains("2x Cola");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PagoItem>> captor = ArgumentCaptor.forClass(List.class);
        verify(pagoItemRepositorio).guardarTodos(org.mockito.ArgumentMatchers.eq(pago.getIdpago()), captor.capture());
        assertThat(captor.getValue()).extracting(PagoItem::getCantidad).containsExactly(1, 2);
    }

    @Test
    void noSePuedenPagarMasUnidadesDeLasQueQuedan() {
        when(pagoItemRepositorio.cantidadPagadaDetalle(101)).thenReturn(1); // queda 1 seco
        when(pagoItemRepositorio.cantidadPagadaDetalle(102)).thenReturn(0);

        assertThatThrownBy(() -> useCase.registrarPagoPorItems(10, List.of(new ItemPagoSolicitado(101, 2)), 0.0,
                "EFECTIVO", null, "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("solo quedan 1");

        verify(pagoRepositorio, never()).guardar(any(Pago.class));
        verify(pagoItemRepositorio, never()).guardarTodos(anyInt(), any());
    }

    @Test
    void unaLineaDeOtraCuentaSeRechaza() {
        assertThatThrownBy(() -> useCase.registrarPagoPorItems(10, List.of(new ItemPagoSolicitado(999, 1)), 0.0,
                "EFECTIVO", null, "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("no pertenece");
    }

    @Test
    void sinProductosElegidosNoSeCobra() {
        assertThatThrownBy(() -> useCase.registrarPagoPorItems(10, List.of(), 0.0, "EFECTIVO", null, "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("al menos un producto");
    }

    @Test
    void lasUnidadesDeLaMismaLineaSeSumanAntesDeValidar() {
        when(pagoItemRepositorio.cantidadPagadaDetalle(101)).thenReturn(0);
        when(pagoItemRepositorio.cantidadPagadaDetalle(102)).thenReturn(0);

        // 2 + 1 = 3 secos, pero la linea solo tiene 2
        assertThatThrownBy(() -> useCase.registrarPagoPorItems(10,
                List.of(new ItemPagoSolicitado(101, 2), new ItemPagoSolicitado(101, 1)), 0.0, "EFECTIVO", null,
                "cajero"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("solo quedan 2");
    }

    @Test
    void laPropinaSeCobraAparteDeLosProductos() {
        var pago = useCase.registrarPagoPorItems(10, List.of(new ItemPagoSolicitado(102, 1)), 0.1, "EFECTIVO",
                null, "cajero");

        assertThat(pago.getMonto()).isEqualTo(0.5);
        assertThat(pago.getPropina()).isEqualTo(0.1);
    }
}
