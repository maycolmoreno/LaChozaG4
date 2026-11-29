package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.entidades.Pedido;
import com.lachozag4.pisip.dominio.entidades.PedidoDetalle;
import com.lachozag4.pisip.dominio.entidades.Producto;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;

class ReporteVentasPorSeccionTest {

	private final IPedidoRepositorio pedidos = mock(IPedidoRepositorio.class);
	private final IPagoRepositorio pagos = mock(IPagoRepositorio.class);
	private final ReporteUseCaseImpl useCase = new ReporteUseCaseImpl(pedidos, pagos);

	private static Producto producto(int id, String nombre, double precio, Categoria categoria) {
		return new Producto(id, nombre, precio, 0, "", null, null, true, false, categoria);
	}

	private static PedidoDetalle linea(Producto p, int cantidad) {
		return new PedidoDetalle(0, p, null, cantidad, p.getPrecio());
	}

	@Test
	void agrupaLasVentasPorCategoriaYOrdenaPorTotal() {
		var piscina = new Categoria(1, "Piscina", "", true);
		var heladeria = new Categoria(2, "Heladería", "", true);
		var entrada = producto(1, "Entrada adulto", 2.0, piscina);
		var cono = producto(2, "Cono", 1.5, heladeria);
		var copa = producto(3, "Copa", 3.0, heladeria);

		var p1 = mock(Pedido.class);
		when(p1.getDetalles()).thenReturn(List.of(linea(entrada, 3), linea(cono, 2)));
		var p2 = mock(Pedido.class);
		when(p2.getDetalles()).thenReturn(List.of(linea(copa, 1), linea(cono, 4)));
		var fecha = LocalDate.of(2026, 11, 29);
		when(pedidos.listarCompletadosPorFecha(fecha)).thenReturn(List.of(p1, p2));
		when(pagos.listarPorFecha(fecha)).thenReturn(List.of());

		var secciones = useCase.obtenerVentasDia(fecha).ventasPorSeccion();

		// Heladería: 2*1.5 + 1*3 + 4*1.5 = 12.0 (7 unidades); Piscina: 3*2 = 6.0 (3 unidades)
		assertThat(secciones).hasSize(2);
		assertThat(secciones.get(0).nombreSeccion()).isEqualTo("Heladería");
		assertThat(secciones.get(0).totalVendido()).isEqualTo(12.0);
		assertThat(secciones.get(0).cantidadVendida()).isEqualTo(7);
		assertThat(secciones.get(1).nombreSeccion()).isEqualTo("Piscina");
		assertThat(secciones.get(1).totalVendido()).isEqualTo(6.0);
	}

	@Test
	void unProductoSinCategoriaVaEnSinCategoria() {
		var suelto = producto(9, "Suelto", 1.0, null);
		var p = mock(Pedido.class);
		when(p.getDetalles()).thenReturn(List.of(linea(suelto, 2)));
		var fecha = LocalDate.of(2026, 11, 29);
		when(pedidos.listarCompletadosPorFecha(fecha)).thenReturn(List.of(p));
		when(pagos.listarPorFecha(fecha)).thenReturn(List.of());

		var secciones = useCase.obtenerVentasDia(fecha).ventasPorSeccion();

		assertThat(secciones).hasSize(1);
		assertThat(secciones.get(0).nombreSeccion()).isEqualTo("Sin categoría");
		assertThat(secciones.get(0).totalVendido()).isEqualTo(2.0);
	}

	@Test
	void sinVentasNoHaySecciones() {
		var fecha = LocalDate.of(2026, 11, 29);
		when(pedidos.listarCompletadosPorFecha(fecha)).thenReturn(List.of());
		when(pagos.listarPorFecha(fecha)).thenReturn(List.of());

		assertThat(useCase.obtenerVentasDia(fecha).ventasPorSeccion()).isEmpty();
	}
}
