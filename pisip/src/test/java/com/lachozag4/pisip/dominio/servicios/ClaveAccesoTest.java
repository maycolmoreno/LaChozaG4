package com.lachozag4.pisip.dominio.servicios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class ClaveAccesoTest {

	@Test
	void generaLaClaveDeEjemploDeLaFichaTecnicaDelSri() {
		// Ejemplo publicado en la ficha tecnica de comprobantes electronicos del SRI
		String clave = ClaveAcceso.generar(LocalDate.of(2011, 10, 21), "1792146739001", 1, "002", "001", 1,
				"12345678");
		assertThat(clave).isEqualTo("2110201101179214673900110020010000000011234567813");
	}

	@Test
	void tiene49DigitosYUnVerificadorValido() {
		String clave = ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 123,
				ClaveAcceso.codigoNumericoAleatorio());
		assertThat(clave).hasSize(49).matches("\\d{49}");
		assertThat(ClaveAcceso.esValida(clave)).isTrue();
	}

	@Test
	void laNotaDeCreditoUsaElTipo04YSuPropioVerificador() {
		String clave = ClaveAcceso.generar(ClaveAcceso.COD_NOTA_CREDITO, LocalDate.of(2026, 11, 29), "1105750077001", 1,
				"001", "001", 3, "12345678");
		assertThat(clave).hasSize(49);
		assertThat(clave.substring(8, 10)).isEqualTo("04");
		assertThat(ClaveAcceso.esValida(clave)).isTrue();
		// la misma numeracion como factura da otra clave
		assertThat(clave).isNotEqualTo(ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 3,
				"12345678"));
	}

	@Test
	void detectaUnaClaveAlterada() {
		String clave = "2110201101179214673900110020010000000011234567813";
		assertThat(ClaveAcceso.esValida(clave)).isTrue();
		assertThat(ClaveAcceso.esValida("2110201101179214673900110020010000000011234567814")).isFalse();
		assertThat(ClaveAcceso.esValida("123")).isFalse();
		assertThat(ClaveAcceso.esValida(null)).isFalse();
	}

	@Test
	void rechazaDatosInvalidos() {
		assertThatThrownBy(() -> ClaveAcceso.generar(LocalDate.now(), "123", 1, "001", "001", 1, "12345678"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> ClaveAcceso.generar(LocalDate.now(), "1105750077001", 3, "001", "001", 1, "12345678"))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> ClaveAcceso.generar(LocalDate.now(), "1105750077001", 1, "001", "001", 0, "12345678"))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
