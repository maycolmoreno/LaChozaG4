package com.lachozag4.pisip.aplicacion.casosuso.impl;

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
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Mesa;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

/** Cancelar con DELETE (lo que usa la web) tambien libera la mesa cuando no queda nada pendiente en ella. */
@ExtendWith(MockitoExtension.class)
class PedidoEliminarMesaUseCaseTest {

    @Mock private IPedidoRepositorio repositorio;
    @Mock private IGestionStockServicio stockServicio;
    @Mock private ICuentaRepositorio cuentaRepositorio;
    @Mock private IMesaRepositorio mesaRepositorio;
    @Mock private PedidoHistorialService historialService;

    @InjectMocks private PedidoUseCaseImpl useCase;

    private static final Mesa MESA_OCUPADA = new Mesa(4, 4, 4, false, 1);

    private void existePedidoEnMesa() {
        var pedido = new Pedido(10, LocalDateTime.now(), null, null, null, Pedido.ESTADO_PENDIENTE, null, null,
                MESA_OCUPADA, null, null, List.of());
        when(repositorio.buscarPorId(10)).thenReturn(Optional.of(pedido));
        when(repositorio.guardar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void eliminarElUltimoPedidoDeLaMesaLaDejaLibre() {
        existePedidoEnMesa();
        when(repositorio.existePedidoActivoPorMesa(eq(4), eq(10))).thenReturn(false);
        when(cuentaRepositorio.buscarAbiertaPorMesa(4)).thenReturn(Optional.empty());
        when(mesaRepositorio.buscarPorId(4)).thenReturn(Optional.of(MESA_OCUPADA));

        useCase.eliminar(10);

        var captor = ArgumentCaptor.forClass(Mesa.class);
        verify(mesaRepositorio).guardar(captor.capture());
        org.assertj.core.api.Assertions.assertThat(captor.getValue().getEstado()).isTrue(); // true = libre
    }

    @Test
    void siQuedanOtrosPedidosActivosLaMesaSigueOcupada() {
        existePedidoEnMesa();
        when(repositorio.existePedidoActivoPorMesa(eq(4), eq(10))).thenReturn(true);
        when(cuentaRepositorio.buscarAbiertaPorMesa(4)).thenReturn(Optional.empty());

        useCase.eliminar(10);

        verify(mesaRepositorio, never()).guardar(any(Mesa.class));
    }

    @Test
    void siLaMesaTieneUnaCuentaAbiertaNoSeLibera() {
        existePedidoEnMesa();
        when(repositorio.existePedidoActivoPorMesa(eq(4), eq(10))).thenReturn(false);
        when(cuentaRepositorio.buscarAbiertaPorMesa(4)).thenReturn(Optional.of(
                new Cuenta(1, LocalDateTime.now(), null, Cuenta.ESTADO_ABIERTA, 5.0, MESA_OCUPADA, null)));

        useCase.eliminar(10);

        verify(mesaRepositorio, never()).guardar(any(Mesa.class));
    }
}
