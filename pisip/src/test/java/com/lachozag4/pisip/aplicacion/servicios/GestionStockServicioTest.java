package com.lachozag4.pisip.aplicacion.servicios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.IProductoRepositorio;

@ExtendWith(MockitoExtension.class)
class GestionStockServicioTest {

    private static final Categoria PLATOS = new Categoria(2, "Platos", "Cocina", true);

    @Mock private IProductoRepositorio productoRepositorio;
    @InjectMocks private GestionStockServicioImpl servicio;

    private static Producto producto(int id, int stock, boolean controlaStock) {
        return new Producto(id, "Producto " + id, 5.0, stock, "", null, null, true, controlaStock, PLATOS);
    }

    private static PedidoDetalle linea(Producto p, int cantidad) {
        return new PedidoDetalle(0, p, null, cantidad, p.getPrecio());
    }

    @Test
    void validarDisponibilidadNoDescuentaNada() {
        var p = producto(1, 10, true);
        when(productoRepositorio.buscarPorId(1)).thenReturn(Optional.of(p));

        assertThatCode(() -> servicio.validarDisponibilidad(List.of(linea(p, 4)))).doesNotThrowAnyException();

        verify(productoRepositorio, never()).actualizar(any(Producto.class));
    }

    @Test
    void validarDisponibilidadSumaLasLineasDelMismoProducto() {
        var p = producto(1, 4, true);
        when(productoRepositorio.buscarPorId(1)).thenReturn(Optional.of(p));

        // 3 + 3 = 6 > 4: cada linea por separado alcanza, juntas no
        assertThatThrownBy(() -> servicio.validarDisponibilidad(List.of(linea(p, 3), linea(p, 3))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Stock insuficiente")
                .hasMessageContaining("Disponible: 4, Solicitado: 6");
    }

    @Test
    void validarDisponibilidadIgnoraLosServiciosSinInventario() {
        var entrada = producto(2, 0, false); // stock 0 pero es un servicio (piscina)
        when(productoRepositorio.buscarPorId(2)).thenReturn(Optional.of(entrada));

        assertThatCode(() -> servicio.validarDisponibilidad(List.of(linea(entrada, 50)))).doesNotThrowAnyException();
    }

    @Test
    void validarYDescontarNoTocaLosServiciosNiLosDejaEnNegativo() {
        var entrada = producto(2, 0, false); // servicio con stock 0
        when(productoRepositorio.buscarPorId(2)).thenReturn(Optional.of(entrada));

        assertThatCode(() -> servicio.validarYDescontar(List.of(linea(entrada, 3)))).doesNotThrowAnyException();

        verify(productoRepositorio, never()).actualizar(any(Producto.class));
    }

    @Test
    void descontarStockDeUnServicioDevuelveElMismoProducto() {
        var entrada = producto(2, 0, false);

        assertThat(entrada.descontarStock(5)).isSameAs(entrada);
        assertThat(entrada.getStockActual()).isZero();
    }

    @Test
    void validarYDescontarSiDescuentaLosProductosConInventario() {
        var seco = producto(1, 10, true);
        when(productoRepositorio.buscarPorId(1)).thenReturn(Optional.of(seco));

        servicio.validarYDescontar(List.of(linea(seco, 4)));

        var captor = org.mockito.ArgumentCaptor.forClass(Producto.class);
        verify(productoRepositorio).actualizar(captor.capture());
        assertThat(captor.getValue().getStockActual()).isEqualTo(6);
    }

    @Test
    void validarDisponibilidadConListaVaciaONulaNoHaceNada() {
        assertThatCode(() -> servicio.validarDisponibilidad(List.of())).doesNotThrowAnyException();
        assertThatCode(() -> servicio.validarDisponibilidad(null)).doesNotThrowAnyException();
    }
}
