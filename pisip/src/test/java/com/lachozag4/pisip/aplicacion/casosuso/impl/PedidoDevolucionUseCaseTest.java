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
import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

/** Cocina o barra devuelven al camarero un pedido que no pueden preparar. */
@ExtendWith(MockitoExtension.class)
class PedidoDevolucionUseCaseTest {

    private static final Categoria BAR = new Categoria(1, "BAR", "Bebidas", true);
    private static final Categoria PLATOS = new Categoria(2, "Platos", "Cocina", true);

    @Mock private IPedidoRepositorio repositorio;
    @Mock private IGestionStockServicio stockServicio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private PedidoHistorialService historialService;

    @InjectMocks private PedidoUseCaseImpl useCase;

    private static PedidoDetalle linea(String nombre, Categoria categoria) {
        var producto = new Producto(nombre.hashCode(), nombre, 2.0, 10, "", null, null, true, categoria);
        return new PedidoDetalle(0, producto, null, 1, 2.0);
    }

    private static Pedido pedido(String estado, Cuenta cuenta, PedidoDetalle... lineas) {
        return new Pedido(10, LocalDateTime.now(), LocalDateTime.now(), null, null, estado, null, null, null, null,
                cuenta, List.of(lineas));
    }

    private void existe(Pedido pedido) {
        when(repositorio.buscarPorId(10)).thenReturn(Optional.of(pedido));
    }

    private void guardaTalCual() {
        when(repositorio.guardar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void cocinaDevuelveUnPedidoSuyoYVuelveAPendienteConElMotivoEnElHistorial() {
        existe(pedido(Pedido.ESTADO_EN_COCINA, null, linea("Seco", PLATOS)));
        guardaTalCual();

        var devuelto = useCase.devolver(10, "  Se acabo el pollo  ", Pedido.DESTINO_COCINA);

        assertThat(devuelto.getEstado()).isEqualTo(Pedido.ESTADO_PENDIENTE);
        assertThat(devuelto.getFechaEnCocina()).isNull();
        assertThat(devuelto.esEditable()).isTrue(); // el camarero ya puede corregirlo
        verify(historialService).registrarEvento(eq(10), eq(PedidoHistorialService.ACCION_DEVOLVER),
                eq(Pedido.ESTADO_EN_COCINA), eq(Pedido.ESTADO_PENDIENTE), eq("Motivo: Se acabo el pollo"));
    }

    @Test
    void laBarraDevuelveUnPedidoSoloDeBebidas() {
        existe(pedido(Pedido.ESTADO_EN_BAR, null, linea("Jugo", BAR)));
        guardaTalCual();

        var devuelto = useCase.devolver(10, "Sin hielo ni fruta", Pedido.DESTINO_BAR);

        assertThat(devuelto.getEstado()).isEqualTo(Pedido.ESTADO_PENDIENTE);
    }

    @Test
    void alDevolverSeLimpianLasMarcasDeAvanceDeAmbasAreas() {
        var mixtoConBarLista = pedido(Pedido.ESTADO_EN_COCINA, null, linea("Jugo", BAR), linea("Seco", PLATOS))
                .conParteLista(Pedido.DESTINO_BAR);
        existe(mixtoConBarLista);
        guardaTalCual();

        var devuelto = useCase.devolver(10, "Falta un ingrediente", Pedido.DESTINO_COCINA);

        assertThat(devuelto.getFechaBarLista()).isNull();
        assertThat(devuelto.getFechaCocinaLista()).isNull();
        assertThat(devuelto.getEstado()).isEqualTo(Pedido.ESTADO_PENDIENTE);
    }

    @Test
    void unAreaSinTrabajoPendienteNoPuedeDevolver() {
        var mixtoConBarLista = pedido(Pedido.ESTADO_EN_COCINA, null, linea("Jugo", BAR), linea("Seco", PLATOS))
                .conParteLista(Pedido.DESTINO_BAR);
        existe(mixtoConBarLista);

        assertThatThrownBy(() -> useCase.devolver(10, "Ya la hice", Pedido.DESTINO_BAR))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("barra no tiene trabajo pendiente");

        verify(repositorio, never()).guardar(any(Pedido.class));
    }

    @Test
    void cocinaNoDevuelveUnPedidoQueSoloTieneBebidas() {
        existe(pedido(Pedido.ESTADO_EN_BAR, null, linea("Jugo", BAR)));

        assertThatThrownBy(() -> useCase.devolver(10, "No es mio", Pedido.DESTINO_COCINA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Cocina no tiene trabajo pendiente");
    }

    @Test
    void elAdminDevuelveCualquierPedidoEnProduccion() {
        existe(pedido(Pedido.ESTADO_EN_COCINA, null, linea("Jugo", BAR), linea("Seco", PLATOS)));
        guardaTalCual();

        var devuelto = useCase.devolver(10, "Revision del administrador", null);

        assertThat(devuelto.getEstado()).isEqualTo(Pedido.ESTADO_PENDIENTE);
    }

    @Test
    void sinMotivoNoSeDevuelve() {
        for (String motivo : new String[] { null, "", "   " }) {
            assertThatThrownBy(() -> useCase.devolver(10, motivo, Pedido.DESTINO_COCINA))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("motivo");
        }

        verify(repositorio, never()).buscarPorId(10);
    }

    @Test
    void soloSeDevuelvePedidosQueEstanEnCocinaOBarra() {
        for (String estado : new String[] { Pedido.ESTADO_PENDIENTE, Pedido.ESTADO_LISTO_PARA_ENTREGA,
                Pedido.ESTADO_COMPLETADO, Pedido.ESTADO_CANCELADO }) {
            existe(pedido(estado, null, linea("Seco", PLATOS)));

            assertThatThrownBy(() -> useCase.devolver(10, "x", Pedido.DESTINO_COCINA))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("en cocina o barra");
        }
    }

    @Test
    void unPedidoDeUnaCuentaYaPagadaNoSePuedeDevolver() {
        var cuentaPagada = new Cuenta(5, LocalDateTime.now(), LocalDateTime.now(), Cuenta.ESTADO_PAGADA, 2.0, null,
                null);
        existe(pedido(Pedido.ESTADO_EN_COCINA, cuentaPagada, linea("Seco", PLATOS)));

        assertThatThrownBy(() -> useCase.devolver(10, "Falta algo", Pedido.DESTINO_COCINA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("PAGADA");

        verify(repositorio, never()).guardar(any(Pedido.class));
    }
}
