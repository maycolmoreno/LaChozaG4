package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

/** Envio a produccion y avance por partes (cocina / barra). */
@ExtendWith(MockitoExtension.class)
class PedidoProduccionUseCaseTest {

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

    private static Pedido pedido(String estado, PedidoDetalle... lineas) {
        return new Pedido(10, LocalDateTime.now(), null, null, null, estado, null, null, null, null, null,
                List.of(lineas));
    }

    private void devolver(Pedido existente) {
        when(repositorio.buscarPorId(10)).thenReturn(Optional.of(existente));
        // lenient: en los casos de rechazo el pedido no llega a guardarse
        org.mockito.Mockito.lenient().when(repositorio.guardar(any(Pedido.class)))
                .thenAnswer(i -> i.getArgument(0));
    }

    // ───────── Envio a produccion ─────────

    @Test
    void enviarACocinaUnPedidoSoloDeBebidasLoDejaEnLaBarra() {
        devolver(pedido(Pedido.ESTADO_PENDIENTE, linea("Jugo", BAR)));

        var enviado = useCase.cambiarEstado(10, Pedido.ESTADO_EN_COCINA); // lo que piden los clientes actuales

        assertThat(enviado.getEstado()).isEqualTo(Pedido.ESTADO_EN_BAR);
    }

    @Test
    void enviarUnPedidoConComidaOMixtoLoDejaEnCocina() {
        devolver(pedido(Pedido.ESTADO_PENDIENTE, linea("Jugo", BAR), linea("Seco", PLATOS)));

        var enviado = useCase.cambiarEstado(10, Pedido.ESTADO_EN_COCINA);

        assertThat(enviado.getEstado()).isEqualTo(Pedido.ESTADO_EN_COCINA);
    }

    @Test
    void pedirBarParaUnPedidoConComidaTambienLoMandaACocina() {
        devolver(pedido(Pedido.ESTADO_PENDIENTE, linea("Seco", PLATOS)));

        var enviado = useCase.cambiarEstado(10, Pedido.ESTADO_EN_BAR);

        assertThat(enviado.getEstado()).isEqualTo(Pedido.ESTADO_EN_COCINA);
    }

    // ───────── Avance por partes ─────────

    @Test
    void cuandoTerminaSoloLaBarraElPedidoMixtoSigueEnProduccionYQuedaRegistrado() {
        devolver(pedido(Pedido.ESTADO_EN_COCINA, linea("Jugo", BAR), linea("Seco", PLATOS)));

        var resultado = useCase.marcarListo(10, Pedido.DESTINO_BAR);

        assertThat(resultado.getEstado()).isEqualTo(Pedido.ESTADO_EN_COCINA);
        assertThat(resultado.barLista()).isTrue();
        assertThat(resultado.cocinaLista()).isFalse();
        verify(historialService).registrarEvento(eq(10), eq(PedidoHistorialService.ACCION_BAR_LISTA),
                eq(Pedido.ESTADO_EN_COCINA), eq(Pedido.ESTADO_EN_COCINA), anyString());
    }

    @Test
    void cuandoTerminaLaUltimaParteElPedidoPasaAListoParaEntregar() {
        var yaConBarLista = pedido(Pedido.ESTADO_EN_COCINA, linea("Jugo", BAR), linea("Seco", PLATOS))
                .conParteLista(Pedido.DESTINO_BAR);
        devolver(yaConBarLista);

        var resultado = useCase.marcarListo(10, Pedido.DESTINO_COCINA);

        assertThat(resultado.getEstado()).isEqualTo(Pedido.ESTADO_LISTO_PARA_ENTREGA);
        verify(historialService).registrarCambioEstado(any(Pedido.class), any(Pedido.class));
    }

    @Test
    void marcarListoSinDestinoTerminaTodasLasPartes() {
        devolver(pedido(Pedido.ESTADO_EN_COCINA, linea("Jugo", BAR), linea("Seco", PLATOS)));

        var resultado = useCase.marcarListo(10, null);

        assertThat(resultado.getEstado()).isEqualTo(Pedido.ESTADO_LISTO_PARA_ENTREGA);
    }

    @Test
    void laBarraNoPuedeTerminarUnPedidoQueNoTieneBebidas() {
        devolver(pedido(Pedido.ESTADO_EN_COCINA, linea("Seco", PLATOS)));

        assertThatThrownBy(() -> useCase.marcarListo(10, Pedido.DESTINO_BAR))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("barra");

        verify(repositorio, never()).guardar(any(Pedido.class));
    }

    @Test
    void marcarListoUnPedidoQueNoEstaEnProduccionSeRechaza() {
        devolver(pedido(Pedido.ESTADO_PENDIENTE, linea("Seco", PLATOS)));

        assertThatThrownBy(() -> useCase.marcarListo(10, Pedido.DESTINO_COCINA))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("en produccion");
    }

    // ───────── Pantallas de cocina y barra ─────────

    @Test
    void cadaPantallaVeSoloLoPendienteDeSuArea() {
        var soloBar = pedido(Pedido.ESTADO_EN_BAR, linea("Jugo", BAR));
        var soloCocina = pedido(Pedido.ESTADO_EN_COCINA, linea("Seco", PLATOS));
        var mixto = pedido(Pedido.ESTADO_EN_COCINA, linea("Jugo", BAR), linea("Seco", PLATOS));
        var mixtoConBarLista = mixto.conParteLista(Pedido.DESTINO_BAR);
        when(repositorio.listarEnProduccion()).thenReturn(List.of(soloBar, soloCocina, mixtoConBarLista));

        var enBarra = useCase.listarPendientesDe(Pedido.DESTINO_BAR);
        var enCocina = useCase.listarPendientesDe(Pedido.DESTINO_COCINA);

        assertThat(enBarra).containsExactly(soloBar);               // el mixto ya termino su parte de barra
        assertThat(enCocina).containsExactly(soloCocina, mixtoConBarLista);
    }

    @Test
    void unDestinoDesconocidoSeRechaza() {
        assertThatThrownBy(() -> useCase.listarPendientesDe("TERRAZA"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("COCINA o BAR");
    }
}
