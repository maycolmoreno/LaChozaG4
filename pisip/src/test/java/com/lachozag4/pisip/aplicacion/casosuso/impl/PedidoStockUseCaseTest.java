package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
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
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

/**
 * El stock se descuenta al enviar el pedido a produccion, no al crearlo: un pedido PENDIENTE no retiene inventario.
 */
@ExtendWith(MockitoExtension.class)
class PedidoStockUseCaseTest {

    private static final Categoria PLATOS = new Categoria(2, "Platos", "Cocina", true);

    @Mock private IPedidoRepositorio repositorio;
    @Mock private IGestionStockServicio stockServicio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private PedidoHistorialService historialService;

    @InjectMocks private PedidoUseCaseImpl useCase;

    private static List<PedidoDetalle> lineas() {
        var producto = new Producto(4, "Seco", 7.5, 10, "", null, null, true, PLATOS);
        return List.of(new PedidoDetalle(0, producto, null, 2, 7.5));
    }

    private static Pedido pedido(String estado, List<PedidoDetalle> detalles) {
        return new Pedido(10, LocalDateTime.now(), null, null, null, estado, null, null, null, null, null, detalles);
    }

    private void existe(Pedido p) {
        when(repositorio.buscarPorId(10)).thenReturn(Optional.of(p));
    }

    private void guardaTalCual() {
        when(repositorio.guardar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
    }

    // ───────── Crear y editar: solo se valida ─────────

    @Test
    void crearUnPedidoSoloComprueba_queAlcanceElStockSinDescontarlo() {
        var detalles = lineas();
        guardaTalCual();

        var creado = useCase.crear(pedido(Pedido.ESTADO_PENDIENTE, detalles));

        assertThat(creado.getEstado()).isEqualTo(Pedido.ESTADO_PENDIENTE);
        verify(stockServicio).validarDisponibilidad(detalles);
        verify(stockServicio, never()).validarYDescontar(any());
    }

    @Test
    void crearFallaSiNoAlcanzaElStockYNoGuardaNada() {
        var detalles = lineas();
        doThrow(new BusinessException("Stock insuficiente para 'Seco'")).when(stockServicio)
                .validarDisponibilidad(detalles);

        assertThatThrownBy(() -> useCase.crear(pedido(Pedido.ESTADO_PENDIENTE, detalles)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Stock insuficiente");

        verify(repositorio, never()).guardar(any(Pedido.class));
    }

    @Test
    void editarUnPedidoPendienteYaNoRestauraNiDescuentaStock() {
        var nuevas = lineas();
        existe(pedido(Pedido.ESTADO_PENDIENTE, lineas()));
        guardaTalCual();

        useCase.actualizar(10, pedido(Pedido.ESTADO_PENDIENTE, nuevas));

        verify(stockServicio).validarDisponibilidad(nuevas);
        verify(stockServicio, never()).restaurar(any());
        verify(stockServicio, never()).validarYDescontar(any());
    }

    // ───────── Enviar a produccion: aqui se descuenta ─────────

    @Test
    void enviarAProduccionDescuentaElStock() {
        var detalles = lineas();
        existe(pedido(Pedido.ESTADO_PENDIENTE, detalles));
        guardaTalCual();

        var enviado = useCase.cambiarEstado(10, Pedido.ESTADO_EN_COCINA);

        assertThat(enviado.getEstado()).isEqualTo(Pedido.ESTADO_EN_COCINA);
        verify(stockServicio).validarYDescontar(detalles);
    }

    @Test
    void siYaNoAlcanzaElStockAlEnviarElPedidoSigueEnPendiente() {
        var detalles = lineas();
        existe(pedido(Pedido.ESTADO_PENDIENTE, detalles));
        doThrow(new BusinessException("Stock insuficiente para 'Seco'")).when(stockServicio)
                .validarYDescontar(detalles);

        assertThatThrownBy(() -> useCase.cambiarEstado(10, Pedido.ESTADO_EN_COCINA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Stock insuficiente");

        verify(repositorio, never()).guardar(any(Pedido.class)); // no avanzo
    }

    @Test
    void otrosCambiosDeEstadoNoVuelvenADescontarElStock() {
        existe(pedido(Pedido.ESTADO_LISTO_PARA_ENTREGA, lineas()));
        guardaTalCual();

        useCase.cambiarEstado(10, Pedido.ESTADO_COMPLETADO);

        verify(stockServicio, never()).validarYDescontar(any());
        verify(stockServicio, never()).restaurar(any());
    }

    // ───────── Cancelar, devolver, eliminar: solo se devuelve lo que se descontó ─────────

    @Test
    void cancelarUnPedidoPendienteNoDevuelveStockPorqueNuncaLoDescontó() {
        existe(pedido(Pedido.ESTADO_PENDIENTE, lineas()));
        guardaTalCual();

        useCase.cambiarEstado(10, Pedido.ESTADO_CANCELADO);

        verify(stockServicio, never()).restaurar(any());
    }

    @Test
    void cancelarUnPedidoYaEnviadoDevuelveElStock() {
        var detalles = lineas();
        existe(pedido(Pedido.ESTADO_EN_COCINA, detalles));
        guardaTalCual();

        useCase.cambiarEstado(10, Pedido.ESTADO_CANCELADO);

        verify(stockServicio).restaurar(detalles);
    }

    @Test
    void devolverUnPedidoAPendienteDevuelveElStockQueYaNoRetiene() {
        var detalles = lineas();
        existe(pedido(Pedido.ESTADO_EN_COCINA, detalles));
        guardaTalCual();

        useCase.devolver(10, "Se acabo el pollo", Pedido.DESTINO_COCINA);

        verify(stockServicio).restaurar(detalles);
    }

    @Test
    void eliminarUnPedidoPendienteNoDevuelveStockYUnoEnviadoSi() {
        var detalles = lineas();
        existe(pedido(Pedido.ESTADO_PENDIENTE, detalles));
        guardaTalCual();
        useCase.eliminar(10);
        verify(stockServicio, never()).restaurar(any());

        existe(pedido(Pedido.ESTADO_EN_COCINA, detalles));
        useCase.eliminar(10);
        verify(stockServicio).restaurar(detalles);
    }
}
