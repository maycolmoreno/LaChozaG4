package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.Usuario;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

/** El camarero cancela sus propios pedidos mientras estan PENDIENTES; el admin, cualquiera. Siempre con motivo. */
@ExtendWith(MockitoExtension.class)
class PedidoCancelacionUseCaseTest {

    @Mock private IPedidoRepositorio repositorio;
    @Mock private IGestionStockServicio stockServicio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private PedidoHistorialService historialService;

    @InjectMocks private PedidoUseCaseImpl useCase;

    private static final Usuario ANA = new Usuario(1, "ana", "x", "Ana", "CAMARERO", true, false);

    private static Pedido pedidoDe(Usuario responsable, String estado) {
        return new Pedido(10, LocalDateTime.now(), null, null, null, estado, null, responsable, null, null, null,
                List.of());
    }

    private void existe(Pedido pedido) {
        when(repositorio.buscarPorId(10)).thenReturn(Optional.of(pedido));
    }

    private void guardaTalCual() {
        when(repositorio.guardar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void elCamareroCancelaSuPropioPedidoPendienteYElMotivoQuedaEnElHistorial() {
        existe(pedidoDe(ANA, Pedido.ESTADO_PENDIENTE));
        guardaTalCual();

        var cancelado = useCase.cancelar(10, "  Error al digitar  ", "ana", false);

        assertThat(cancelado.getEstado()).isEqualTo(Pedido.ESTADO_CANCELADO);
        // Un pedido PENDIENTE nunca descontó stock: no hay nada que devolver
        verify(stockServicio, never()).restaurar(any());
        verify(historialService).registrarCambioEstado(any(Pedido.class), any(Pedido.class),
                eq("Motivo: Error al digitar"));
    }

    @Test
    void elCamareroNoPuedeCancelarElPedidoDeOtroCompanero() {
        existe(pedidoDe(ANA, Pedido.ESTADO_PENDIENTE));

        assertThatThrownBy(() -> useCase.cancelar(10, "No era mio", "luis", false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("que tomaste");

        verify(repositorio, never()).guardar(any(Pedido.class));
    }

    @Test
    void elCamareroNoPuedeCancelarUnPedidoYaEnviadoACocinaOBarra() {
        existe(pedidoDe(ANA, Pedido.ESTADO_EN_COCINA));

        assertThatThrownBy(() -> useCase.cancelar(10, "Cambio de opinion", "ana", false))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("solo el administrador");

        verify(repositorio, never()).guardar(any(Pedido.class));
        verify(stockServicio, never()).restaurar(any());
    }

    @Test
    void elAdminCancelaPedidosDeOtrosYEnCualquierEstadoActivo() {
        existe(pedidoDe(ANA, Pedido.ESTADO_EN_COCINA));
        guardaTalCual();

        var cancelado = useCase.cancelar(10, "Plato agotado", "admin", true);

        assertThat(cancelado.getEstado()).isEqualTo(Pedido.ESTADO_CANCELADO);
        verify(stockServicio).restaurar(any());
    }

    @Test
    void sinMotivoNoSeCancelaNiSiquieraElAdmin() {
        for (String motivo : new String[] { null, "", "   " }) {
            assertThatThrownBy(() -> useCase.cancelar(10, motivo, "admin", true))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("motivo");
        }

        verify(repositorio, never()).buscarPorId(10);
        verify(repositorio, never()).guardar(any(Pedido.class));
    }

    @Test
    void unPedidoSinResponsableSoloLoCancelaElAdmin() {
        existe(pedidoDe(null, Pedido.ESTADO_PENDIENTE));

        assertThatThrownBy(() -> useCase.cancelar(10, "x", "ana", false))
                .isInstanceOf(BusinessException.class);
    }
}
