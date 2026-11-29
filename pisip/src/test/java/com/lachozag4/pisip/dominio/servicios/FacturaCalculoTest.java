package com.lachozag4.pisip.dominio.servicios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;

class FacturaCalculoTest {

	private static LineaVenta linea(String nombre, int cantidad, double precio, double tarifa) {
		return new LineaVenta("P1", nombre, cantidad, precio, tarifa);
	}

	@Test
	void sacaBaseEIvaDeUnPrecioConIva() {
		var r = FacturaCalculo.calcular(List.of(linea("Cono", 1, 1.15, 15)));
		assertThat(r.totalSinImpuestos()).isEqualTo(1.00);
		assertThat(r.totalIva()).isEqualTo(0.15);
		assertThat(r.importeTotal()).isEqualTo(1.15);
		assertThat(r.impuestos()).hasSize(1);
		assertThat(r.impuestos().get(0).codigoPorcentaje()).isEqualTo("4");
	}

	@Test
	void elImporteTotalCoincideConLoCobradoEnVariosCasos() {
		// Importes cobrados (precio con IVA x cantidad); la factura debe dar exactamente lo mismo
		double[][] casos = { { 6.50, 1 }, { 1.50, 3 }, { 2.35, 7 }, { 0.99, 11 }, { 12.34, 2 }, { 99.99, 1 }, { 3.33, 9 } };
		for (double[] c : casos) {
			var r = FacturaCalculo.calcular(List.of(linea("X", (int) c[1], c[0], 15)));
			double cobrado = FacturaCalculo.redondear(c[0] * c[1]);
			assertThat(r.importeTotal()).as("importe de %s x %s", c[0], c[1]).isEqualTo(cobrado);
			assertThat(FacturaCalculo.redondear(r.totalSinImpuestos() + r.totalIva())).isEqualTo(cobrado);
		}
	}

	@Test
	void lasBasesDeLasLineasSumanLaBaseDelTotal() {
		var r = FacturaCalculo.calcular(List.of(linea("A", 3, 1.50, 15), linea("B", 2, 2.35, 15), linea("C", 5, 0.99, 15)));
		double suma = r.lineas().stream().mapToDouble(l -> l.baseSinIva()).sum();
		assertThat(FacturaCalculo.redondear(suma)).isEqualTo(r.totalSinImpuestos());
	}

	@Test
	void separaPorTarifaYUnProductoSinIvaNoPagaIva() {
		var r = FacturaCalculo.calcular(List.of(linea("Con IVA", 1, 1.15, 15), linea("Sin IVA", 2, 5.00, 0)));
		assertThat(r.impuestos()).hasSize(2);
		assertThat(r.totalIva()).isEqualTo(0.15);
		assertThat(r.totalSinImpuestos()).isEqualTo(11.00);
		assertThat(r.importeTotal()).isEqualTo(11.15);
	}

	@Test
	void precioUnitarioConSeisDecimales() {
		var r = FacturaCalculo.calcular(List.of(linea("Trio", 3, 1.00, 15)));
		// 3.00 con IVA -> base 2.61; precio unitario 0.87
		assertThat(r.lineas().get(0).baseSinIva()).isEqualTo(2.61);
		assertThat(r.lineas().get(0).precioUnitarioSinIva()).isEqualTo(0.87);
	}

	@Test
	void rechazaTarifasQueNoSabeFacturarYListasVacias() {
		assertThatThrownBy(() -> FacturaCalculo.calcular(List.of(linea("X", 1, 1.0, 7.5))))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> FacturaCalculo.calcular(List.of())).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> FacturaCalculo.calcular(List.of(linea("X", 0, 1.0, 15))))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
