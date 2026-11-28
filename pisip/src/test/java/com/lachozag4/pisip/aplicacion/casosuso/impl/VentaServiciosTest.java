package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPagoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPedidoUseCase;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.CajaTurno;
import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.entidades.Cuenta;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.entidades.Usuario;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;

/** Venta de servicios (ingreso a piscina): sin stock, sin cocina, cobro directo en caja. */
@ExtendWith(MockitoExtension.class)
class VentaServiciosTest {

    private static final Categoria PISCINA = new Categoria(9, "Piscina", "Ingreso", true);

    private static Producto entradaAdulto() {
        return new Producto(20, "Entrada adulto", 2.0, 0, "", null, null, true, false, PISCINA);
    }

    private static Producto seco() {
        return new Producto(4, "Seco de pollo", 7.5, 10, "", null, null, true, PISCINA);
    }

    private static PedidoDetalle detalle(Producto p, int cantidad) {
        return new PedidoDetalle(0, p, null, cantidad, p.getPrecio());
    }

    @Test
    void productoServicioNuncaTieneFaltaDeStock() {
        assertThat(entradaAdulto().hayStockDisponible(500)).isTrue();
        assertThat(entradaAdulto().isControlaStock()).isFalse();
        assertThat(seco().isControlaStock()).isTrue();
        assertThat(seco().hayStockDisponible(11)).isFalse();
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    class PedidoSoloServicios {

        @Mock private IPedidoRepositorio repositorio;
        @Mock private IGestionStockServicio stockServicio;
        @Mock private ICuentaRepositorio cuentaRepositorio;
        @Mock private IMesaRepositorio mesaRepositorio;
        @Mock private PedidoHistorialService historialService;
        @InjectMocks private PedidoUseCaseImpl useCase;

        @Test
        void pedidoSoloDeEntradasNaceCompletadoSinPasarPorCocina() {
            var pedido = new Pedido(0, LocalDateTime.now(), null, null, null, null, null, null, null, null, null,
                    List.of(detalle(entradaAdulto(), 2)));
            when(repositorio.guardar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));

            var creado = useCase.crear(pedido);

            assertThat(creado.getEstado()).isEqualTo(Pedido.ESTADO_COMPLETADO);
            assertThat(creado.getFechaEntregado()).isNotNull();
        }

        @Test
        void pedidoMixtoComidaYEntradaSigueElFlujoNormalDeCocina() {
            var pedido = new Pedido(0, LocalDateTime.now(), null, null, null, null, null, null, null, null, null,
                    List.of(detalle(entradaAdulto(), 1), detalle(seco(), 1)));
            when(repositorio.guardar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));

            var creado = useCase.crear(pedido);

            assertThat(creado.getEstado()).isEqualTo(Pedido.ESTADO_PENDIENTE);
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    class VentaDirecta {

        @Mock private IPedidoUseCase pedidoUseCase;
        @Mock private ICuentaRepositorio cuentaRepositorio;
        @Mock private IPedidoRepositorio pedidoRepositorio;
        @Mock private IPagoUseCase pagoUseCase;
        @Mock private ICajaTurnoRepositorio cajaRepositorio;
        @InjectMocks private VentaDirectaUseCaseImpl useCase;

        private final Usuario cajero = org.mockito.Mockito.mock(Usuario.class);

        @Test
        void rechazaComidaEnVentaDirecta() {
            assertThatThrownBy(() -> useCase.registrar(cajero, null, List.of(detalle(seco(), 1)), "EFECTIVO", null))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("solo admite servicios");

            verify(pedidoUseCase, never()).crear(any());
            verify(pagoUseCase, never()).registrarPago(anyInt(), anyDouble(), anyString(), any(), anyString());
        }

        @Test
        void exigeCajaAbiertaAntesDeCrearNada() {
            when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.empty());

            assertThatThrownBy(
                    () -> useCase.registrar(cajero, null, List.of(detalle(entradaAdulto(), 1)), "EFECTIVO", null))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("caja abierta");

            verify(pedidoUseCase, never()).crear(any());
        }

        @Test
        void cobraElTotalExactoDeLasEntradasSinMesaNiCliente() {
            // 2 adultos x 2.00 + 3 ninos x 1.00 = 7.00
            var nino = new Producto(21, "Entrada nino", 1.0, 0, "", null, null, true, false, PISCINA);
            var detalles = List.of(detalle(entradaAdulto(), 2), detalle(nino, 3));

            when(cajaRepositorio.buscarCajaAbierta()).thenReturn(Optional.of(org.mockito.Mockito.mock(CajaTurno.class)));
            when(cajero.getUsername()).thenReturn("cajero1");
            when(pedidoUseCase.crear(any(Pedido.class))).thenAnswer(i -> {
                Pedido p = i.getArgument(0);
                return new Pedido(7, p.getFecha(), null, null, null, Pedido.ESTADO_COMPLETADO, p.getObservaciones(),
                        cajero, null, null, null, p.getDetalles());
            });
            when(cuentaRepositorio.guardar(any(Cuenta.class)))
                    .thenAnswer(i -> {
                        Cuenta c = i.getArgument(0);
                        return new Cuenta(55, c.getFechaApertura(), null, Cuenta.ESTADO_ABIERTA, 0.0, null, null);
                    });
            when(pedidoRepositorio.actualizar(any(Pedido.class))).thenAnswer(i -> i.getArgument(0));
            when(pedidoRepositorio.buscarPorId(7)).thenReturn(Optional.empty());

            var resultado = useCase.registrar(cajero, null, detalles, "efectivo", null);

            assertThat(resultado.getEstado()).isEqualTo(Pedido.ESTADO_COMPLETADO);
            verify(pagoUseCase).registrarPago(eq(55), eq(7.0), eq("efectivo"), isNull(), eq("cajero1"));
        }
    }
}
