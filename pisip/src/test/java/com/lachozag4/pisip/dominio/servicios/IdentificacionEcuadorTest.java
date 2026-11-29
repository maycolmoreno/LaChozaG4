package com.lachozag4.pisip.dominio.servicios;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.lachozag4.pisip.dominio.servicios.IdentificacionEcuador.Tipo;

class IdentificacionEcuadorTest {

	@Test
	void reconoceCedulaValida() {
		assertThat(IdentificacionEcuador.clasificar("1710034065")).isEqualTo(Tipo.CEDULA);
	}

	@Test
	void rechazaCedulaConDigitoVerificadorMalo() {
		assertThat(IdentificacionEcuador.clasificar("1710034066")).isNull();
	}

	@Test
	void rechazaProvinciaInexistente() {
		assertThat(IdentificacionEcuador.cedulaValida("9910034065")).isFalse();
	}

	@Test
	void reconoceRucDePersonaNatural() {
		assertThat(IdentificacionEcuador.clasificar("1710034065001")).isEqualTo(Tipo.RUC);
	}

	@Test
	void rechazaRucSinEstablecimiento() {
		assertThat(IdentificacionEcuador.clasificar("1710034065000")).isNull();
	}

	@Test
	void reconoceRucDeSociedad() {
		assertThat(IdentificacionEcuador.clasificar("1790012344001")).isEqualTo(Tipo.RUC);
		assertThat(IdentificacionEcuador.clasificar("1790012345001")).isNull();
	}

	@Test
	void consumidorFinal() {
		assertThat(IdentificacionEcuador.clasificar("9999999999999")).isEqualTo(Tipo.CONSUMIDOR_FINAL);
	}

	@Test
	void pasaporteEsAlfanumericoYNoSoloNumeros() {
		assertThat(IdentificacionEcuador.clasificar("AB123456")).isEqualTo(Tipo.PASAPORTE);
		assertThat(IdentificacionEcuador.clasificar("12345")).isNull();
		assertThat(IdentificacionEcuador.clasificar("AB")).isNull();
		assertThat(IdentificacionEcuador.clasificar(null)).isNull();
		assertThat(IdentificacionEcuador.clasificar("   ")).isNull();
	}
}
