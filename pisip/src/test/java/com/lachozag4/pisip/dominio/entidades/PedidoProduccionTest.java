package com.lachozag4.pisip.dominio.entidades;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Separacion cocina / barra: el destino sale de la categoria de cada producto. */
class PedidoProduccionTest {

    private static final Categoria BAR = new Categoria(1, "BAR", "Bebidas", true);
    private static final Categoria PLATOS = new Categoria(2, "Platos", "Cocina", true);
    private static final Categoria PISCINA = new Categoria(3, "Piscina", "Ingreso", true);

    private static PedidoDetalle linea(String nombre, Categoria categoria, boolean controlaStock) {
        var producto = new Producto(nombre.hashCode(), nombre, 2.0, 10, "", null, null, true, controlaStock, categoria);
        return new PedidoDetalle(0, producto, null, 1, 2.0);
    }

    private static Pedido pedido(String estado, PedidoDetalle... lineas) {
        return new Pedido(1, LocalDateTime.now(), null, null, null, estado, null, null, null, null, null,
                List.of(lineas));
    }

    private static final PedidoDetalle JUGO = linea("Jugo", BAR, true);
    private static final PedidoDetalle SECO = linea("Seco", PLATOS, true);
    private static final PedidoDetalle ENTRADA = linea("Entrada", PISCINA, false);

    @Test
    void laCategoriaBarSeReconocePorNombreSinImportarMayusculas() {
        assertThat(new Categoria(1, " bar ", "", true).esBar()).isTrue();
        assertThat(new Categoria(1, "Bebidas", "", true).esBar()).isFalse();
    }

    @Test
    void clasificaElDestinoSegunElContenido() {
        assertThat(pedido("PENDIENTE", JUGO).destinoProduccion()).isEqualTo("BAR");
        assertThat(pedido("PENDIENTE", SECO).destinoProduccion()).isEqualTo("COCINA");
        assertThat(pedido("PENDIENTE", JUGO, SECO).destinoProduccion()).isEqualTo("MIXTO");
        assertThat(pedido("PENDIENTE", ENTRADA).destinoProduccion()).isEqualTo("SIN_PRODUCCION");
    }

    @Test
    void losServiciosNoCuentanComoTrabajoDeCocinaNiDeBarra() {
        var soloEntradaYJugo = pedido("PENDIENTE", ENTRADA, JUGO);
        assertThat(soloEntradaYJugo.tieneItemsDeCocina()).isFalse();
        assertThat(soloEntradaYJugo.estadoDeProduccion()).isEqualTo(Pedido.ESTADO_EN_BAR);
    }

    @Test
    void unPedidoSoloDeBebidasVaALaBarraYUnoMixtoOConComidaVaACocina() {
        assertThat(pedido("PENDIENTE", JUGO).estadoDeProduccion()).isEqualTo(Pedido.ESTADO_EN_BAR);
        assertThat(pedido("PENDIENTE", SECO).estadoDeProduccion()).isEqualTo(Pedido.ESTADO_EN_COCINA);
        assertThat(pedido("PENDIENTE", JUGO, SECO).estadoDeProduccion()).isEqualTo(Pedido.ESTADO_EN_COCINA);
    }

    @Test
    void sinItemsIdentificablesSeMantieneElComportamientoAnteriorYVaACocina() {
        assertThat(pedido("PENDIENTE").estadoDeProduccion()).isEqualTo(Pedido.ESTADO_EN_COCINA);
    }

    @Test
    void enUnPedidoMixtoCadaAreaTerminaPorSeparadoYElPedidoQuedaListoAlTerminarAmbas() {
        var mixto = pedido(Pedido.ESTADO_EN_COCINA, JUGO, SECO);
        assertThat(mixto.pendienteEnCocina()).isTrue();
        assertThat(mixto.pendienteEnBar()).isTrue();

        // La barra termina primero: el pedido sigue en produccion porque falta cocina
        var barLista = mixto.conParteLista(Pedido.DESTINO_BAR);
        assertThat(barLista.getEstado()).isEqualTo(Pedido.ESTADO_EN_COCINA);
        assertThat(barLista.barLista()).isTrue();
        assertThat(barLista.cocinaLista()).isFalse();
        assertThat(barLista.pendienteEnBar()).isFalse();
        assertThat(barLista.pendienteEnCocina()).isTrue();
        assertThat(barLista.getFechaBarLista()).isNotNull();

        // Al terminar cocina, el pedido queda listo para entregar
        var todoListo = barLista.conParteLista(Pedido.DESTINO_COCINA);
        assertThat(todoListo.getEstado()).isEqualTo(Pedido.ESTADO_LISTO_PARA_ENTREGA);
        assertThat(todoListo.getFechaListoParaEntrega()).isNotNull();
    }

    @Test
    void unPedidoSoloDeBarraQuedaListoCuandoTerminaLaBarra() {
        var soloBar = pedido(Pedido.ESTADO_EN_BAR, JUGO);

        var listo = soloBar.conParteLista(Pedido.DESTINO_BAR);

        assertThat(listo.getEstado()).isEqualTo(Pedido.ESTADO_LISTO_PARA_ENTREGA);
    }

    @Test
    void cadaAreaSoloPuedeTerminarSuPropiaParte() {
        assertThatThrownBy(() -> pedido(Pedido.ESTADO_EN_BAR, JUGO).conParteLista(Pedido.DESTINO_COCINA))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cocina");
        assertThatThrownBy(() -> pedido(Pedido.ESTADO_EN_COCINA, SECO).conParteLista(Pedido.DESTINO_BAR))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("barra");
    }

    @Test
    void soloUnPedidoEnProduccionPuedeMarcarseListo() {
        assertThatThrownBy(() -> pedido(Pedido.ESTADO_PENDIENTE, SECO).conParteLista(Pedido.DESTINO_COCINA))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("en produccion");
        assertThatThrownBy(() -> pedido(Pedido.ESTADO_EN_COCINA, SECO).conParteLista("OTRO"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elAdminTerminaTodasLasPartesPendientesDeUnaVez() {
        var mixto = pedido(Pedido.ESTADO_EN_COCINA, JUGO, SECO);

        var listo = mixto.conTodoLista();

        assertThat(listo.getEstado()).isEqualTo(Pedido.ESTADO_LISTO_PARA_ENTREGA);
        assertThat(listo.getFechaCocinaLista()).isNotNull();
        assertThat(listo.getFechaBarLista()).isNotNull();
    }

    @Test
    void elAvanceSeConservaAlCambiarOtrosDatosDelPedido() {
        var conBarLista = pedido(Pedido.ESTADO_EN_COCINA, JUGO, SECO).conParteLista(Pedido.DESTINO_BAR);

        var conCuenta = conBarLista.conCuenta(null);

        assertThat(conCuenta.getFechaBarLista()).isEqualTo(conBarLista.getFechaBarLista());
        assertThat(conCuenta.barLista()).isTrue();
    }
}
