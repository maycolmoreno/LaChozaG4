package com.lachozag4.pisip.dominio.servicios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.LineaFactura;
import com.lachozag4.pisip.dominio.servicios.NotaCreditoCalculo.Seleccion;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlBuilder;
import com.lachozag4.pisip.infraestructura.sri.FacturaXmlLector;

class NotaCreditoCalculoTest {

	/** Factura de verdad (calculo + XML) y sus lineas leidas de vuelta, como lo hace el sistema. */
	private static List<LineaFactura> lineasDe(FacturaCalculo.Resultado calculo) {
		String xml = FacturaXmlBuilder.construir(
				new FacturaXmlBuilder.Emisor("1105750077001", "La Choza", "La Choza", "Calle 1", "001", "001", true),
				new FacturaXmlBuilder.Comprador("07", "9999999999999", "CONSUMIDOR FINAL", null, null, null),
				ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 1, "12345678"), 1, 1,
				LocalDate.of(2026, 11, 29), calculo, List.of(new FacturaXmlBuilder.PagoFactura("01", calculo.importeTotal())));
		return FacturaXmlLector.lineas(xml);
	}

	private static FacturaCalculo.Resultado factura() {
		return FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Cono", 3, 1.50, 15),
				new LineaVenta("P2", "Helado doble", 2, 2.35, 15), new LineaVenta("P3", "Entrada niño", 1, 1.00, 0)));
	}

	@Test
	void sinSeleccionAcreditaTodoYDaExactamenteLoMismoQueLaFactura() {
		var f = factura();
		var nc = NotaCreditoCalculo.calcular(lineasDe(f), Map.of(), List.of());

		assertThat(nc.valorModificacion()).isEqualTo(f.importeTotal());
		assertThat(nc.totalSinImpuestos()).isEqualTo(f.totalSinImpuestos());
		assertThat(nc.totalIva()).isEqualTo(f.totalIva());
		assertThat(nc.lineas()).hasSize(3);
		assertThat(nc.impuestos()).hasSameSizeAs(f.impuestos());
	}

	@Test
	void acreditaSoloLasLineasYCantidadesElegidas() {
		var lineas = lineasDe(factura());
		// 1 de las 3 unidades del cono: 1.50 con IVA
		var nc = NotaCreditoCalculo.calcular(lineas, Map.of(), List.of(new Seleccion(1, 1)));

		assertThat(nc.lineas()).hasSize(1);
		assertThat(nc.lineas().get(0).cantidad()).isEqualTo(1);
		assertThat(nc.valorModificacion()).isEqualTo(1.50);
		assertThat(FacturaCalculo.redondear(nc.totalSinImpuestos() + nc.totalIva())).isEqualTo(1.50);
	}

	@Test
	void unaLineaSinIvaNoAcreditaIva() {
		var nc = NotaCreditoCalculo.calcular(lineasDe(factura()), Map.of(), List.of(new Seleccion(3, 1)));
		assertThat(nc.totalIva()).isEqualTo(0.0);
		assertThat(nc.valorModificacion()).isEqualTo(1.00);
		assertThat(nc.impuestos().get(0).codigoPorcentaje()).isEqualTo("0");
	}

	@Test
	void loYaAcreditadoNoSePuedeAcreditarOtraVez() {
		var lineas = lineasDe(factura());
		// ya se acreditaron 2 de las 3 unidades del cono
		Map<Integer, Integer> ya = Map.of(1, 2);

		assertThatThrownBy(() -> NotaCreditoCalculo.calcular(lineas, ya, List.of(new Seleccion(1, 2))))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("solo se puede acreditar 1 unidad");

		var nc = NotaCreditoCalculo.calcular(lineas, ya, List.of(new Seleccion(1, 1)));
		assertThat(nc.valorModificacion()).isEqualTo(1.50);
	}

	@Test
	void conTodoLoDemasAcreditadoSinSeleccionSoloQuedaLoPendiente() {
		var lineas = lineasDe(factura());
		Map<Integer, Integer> ya = Map.of(1, 3, 2, 2); // queda solo la entrada
		var nc = NotaCreditoCalculo.calcular(lineas, ya, List.of());
		assertThat(nc.lineas()).hasSize(1);
		assertThat(nc.valorModificacion()).isEqualTo(1.00);
	}

	@Test
	void lasPartesQueCompletanUnaLineaSumanExactamenteLaBaseOriginal() {
		var f = FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Trío", 3, 1.00, 15)));
		var lineas = lineasDe(f); // 3.00 con IVA: base 2.61
		double base1 = NotaCreditoCalculo.calcular(lineas, Map.of(), List.of(new Seleccion(1, 1))).lineas().get(0).base();
		double base2 = NotaCreditoCalculo.calcular(lineas, Map.of(1, 1), List.of(new Seleccion(1, 1))).lineas().get(0).base();
		double base3 = NotaCreditoCalculo.calcular(lineas, Map.of(1, 2), List.of(new Seleccion(1, 1))).lineas().get(0).base();
		assertThat(FacturaCalculo.redondear(base1 + base2 + base3)).isEqualTo(2.61);
	}

	@Test
	void sinNadaPorAcreditarOConDatosInvalidosDaUnErrorClaro() {
		var lineas = lineasDe(factura());
		assertThatThrownBy(() -> NotaCreditoCalculo.calcular(lineas, Map.of(1, 3, 2, 2, 3, 1), List.of()))
				.hasMessageContaining("ya fue acreditada por completo");
		assertThatThrownBy(() -> NotaCreditoCalculo.calcular(lineas, Map.of(), List.of(new Seleccion(9, 1))))
				.hasMessageContaining("no pertenece");
		assertThatThrownBy(() -> NotaCreditoCalculo.calcular(lineas, Map.of(), List.of(new Seleccion(1, 0))))
				.hasMessageContaining("mayor a 0");
	}

	@Test
	void disponiblesMuestraCuantoQuedaPorLinea() {
		var d = NotaCreditoCalculo.disponibles(lineasDe(factura()), Map.of(1, 2));
		assertThat(d).hasSize(3);
		assertThat(d.get(0).descripcion()).isEqualTo("Cono");
		assertThat(d.get(0).cantidad()).isEqualTo(3);
		assertThat(d.get(0).acreditado()).isEqualTo(2);
		assertThat(d.get(0).disponible()).isEqualTo(1);
		assertThat(d.get(0).precioConIva()).isEqualTo(1.50);
		assertThat(d.get(1).disponible()).isEqualTo(2);
	}
}
