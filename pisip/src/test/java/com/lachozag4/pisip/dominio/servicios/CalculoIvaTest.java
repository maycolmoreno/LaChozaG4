package com.lachozag4.pisip.dominio.servicios;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CalculoIvaTest {

	@Test
	void sacaLaBaseDeUnPrecioConIva() {
		// $1,15 con IVA 15 % = $1,00 de base + $0,15 de IVA
		assertThat(CalculoIva.base(1.15, 15)).isEqualTo(1.00);
		assertThat(CalculoIva.iva(1.15, 15)).isEqualTo(0.15);
	}

	@Test
	void baseMasIvaSiempreSumaElImporte() {
		for (double importe : new double[] { 0.01, 0.99, 1.50, 7.77, 12.34, 99.99, 1234.56 }) {
			assertThat(CalculoIva.redondear(CalculoIva.base(importe, 15) + CalculoIva.iva(importe, 15)))
					.isEqualTo(CalculoIva.redondear(importe));
		}
	}

	@Test
	void tarifaCeroNoSacaIva() {
		assertThat(CalculoIva.base(5.00, 0)).isEqualTo(5.00);
		assertThat(CalculoIva.iva(5.00, 0)).isEqualTo(0.0);
	}
}
