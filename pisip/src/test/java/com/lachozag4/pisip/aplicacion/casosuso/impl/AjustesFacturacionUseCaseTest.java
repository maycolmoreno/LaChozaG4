package com.lachozag4.pisip.aplicacion.casosuso.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase.DatosCorreo;
import com.lachozag4.pisip.aplicacion.casosuso.impl.FacturaUseCaseTest.CorreoSimulado;
import com.lachozag4.pisip.aplicacion.casosuso.impl.FacturaUseCaseTest.SriSimulado;
import com.lachozag4.pisip.aplicacion.excepciones.BusinessException;
import com.lachozag4.pisip.dominio.entidades.ConfiguracionCorreo;
import com.lachozag4.pisip.dominio.entidades.FirmaElectronica;
import com.lachozag4.pisip.dominio.entidades.Negocio;
import com.lachozag4.pisip.dominio.repositorios.IConfiguracionCorreoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IFirmaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.infraestructura.seguridad.CifradorAesGcm;
import com.lachozag4.pisip.soporte.P12Pruebas;

class AjustesFacturacionUseCaseTest {

	static class FirmaEnMemoria implements IFirmaRepositorio {
		FirmaElectronica guardada;

		@Override public Optional<FirmaElectronica> obtener() { return Optional.ofNullable(guardada); }
		@Override public void guardar(FirmaElectronica f) { guardada = f; }
		@Override public void eliminar() { guardada = null; }
	}

	static class CorreoEnMemoria implements IConfiguracionCorreoRepositorio {
		ConfiguracionCorreo guardada;

		@Override public Optional<ConfiguracionCorreo> obtener() { return Optional.ofNullable(guardada); }
		@Override public void guardar(ConfiguracionCorreo c) { guardada = c; }
		@Override public void eliminar() { guardada = null; }
	}

	@TempDir
	Path tmp;

	private FirmaEnMemoria firmas;
	private CorreoEnMemoria configuraciones;
	private SriSimulado sri;
	private CorreoSimulado correo;
	private CifradorAesGcm cifrador;
	private AjustesFacturacionUseCaseImpl useCase;

	@BeforeEach
	void preparar() {
		firmas = new FirmaEnMemoria();
		configuraciones = new CorreoEnMemoria();
		sri = new SriSimulado();
		sri.firma = false; // sin firma de entorno por defecto
		correo = new CorreoSimulado();
		correo.configurado = false;
		cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		INegocioRepositorio negocios = mock(INegocioRepositorio.class);
		when(negocios.obtener()).thenReturn(new Negocio("La Choza", "Restaurante", null, "$", null, null, null, null, "001",
				"001", "Contribuyente Régimen RIMPE", 1));
		useCase = new AjustesFacturacionUseCaseImpl(firmas, configuraciones, cifrador, sri, correo, negocios);
	}

	// ───────────── Firma ─────────────

	@Test
	void sinNadaConfiguradoElEstadoDiceNinguna() {
		var e = useCase.estadoFirma();
		assertThat(e.configurada()).isFalse();
		assertThat(e.origen()).isEqualTo("NINGUNA");
	}

	@Test
	void subeLaFirmaLaValidaYMuestraElTitularYElVencimiento() throws Exception {
		byte[] p12 = P12Pruebas.vigente(tmp, "Juan Perez", "clave123");

		var e = useCase.guardarFirma(p12, "clave123", "admin");

		assertThat(e.configurada()).isTrue();
		assertThat(e.origen()).isEqualTo("BASE_DE_DATOS");
		assertThat(e.titular()).isEqualTo("Juan Perez");
		assertThat(e.vencida()).isFalse();
		assertThat(e.diasParaVencer()).isBetween(28L, 30L);
		assertThat(e.subidaPor()).isEqualTo("admin");
	}

	@Test
	void laClaveSeGuardaCifradaYElArchivoIntacto() throws Exception {
		byte[] p12 = P12Pruebas.vigente(tmp, "Juan Perez", "clave123");
		useCase.guardarFirma(p12, "clave123", "admin");

		FirmaElectronica f = firmas.guardada;
		assertThat(f.claveCifrada()).isNotEqualTo("clave123").doesNotContain("clave123");
		assertThat(cifrador.descifrar(f.claveCifrada())).isEqualTo("clave123");
		assertThat(f.archivo()).isEqualTo(p12);
	}

	@Test
	void unaClaveIncorrectaSeRechazaYNoSeGuardaNada() throws Exception {
		byte[] p12 = P12Pruebas.vigente(tmp, "Juan Perez", "clave123");
		assertThatThrownBy(() -> useCase.guardarFirma(p12, "otra-clave", "admin"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("La clave no corresponde");
		assertThat(firmas.guardada).isNull();
	}

	@Test
	void unArchivoQueNoEsUnaFirmaSeRechaza() {
		assertThatThrownBy(() -> useCase.guardarFirma("esto no es una firma".getBytes(), "x", "admin"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("no es una firma electrónica válida");
		assertThat(firmas.guardada).isNull();
	}

	@Test
	void unaFirmaVencidaSeRechazaConLaFechaDeVencimiento() throws Exception {
		byte[] vencida = P12Pruebas.vencida(tmp, "Juan Perez", "clave123");
		assertThatThrownBy(() -> useCase.guardarFirma(vencida, "clave123", "admin"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("vencida desde el 02/01/2020");
		assertThat(firmas.guardada).isNull();
	}

	@Test
	void faltaElArchivoOLaClave() throws Exception {
		assertThatThrownBy(() -> useCase.guardarFirma(null, "x", "a")).isInstanceOf(BusinessException.class).hasMessageContaining("archivo");
		assertThatThrownBy(() -> useCase.guardarFirma(new byte[0], "x", "a")).isInstanceOf(BusinessException.class);
		byte[] p12 = P12Pruebas.vigente(tmp, "Juan Perez", "clave123");
		assertThatThrownBy(() -> useCase.guardarFirma(p12, "  ", "a")).isInstanceOf(BusinessException.class).hasMessageContaining("clave");
		assertThatThrownBy(() -> useCase.guardarFirma(new byte[2_000_000], "x", "a")).isInstanceOf(BusinessException.class)
				.hasMessageContaining("demasiado grande");
	}

	@Test
	void cargarUnaFirmaNuevaReemplazaLaAnterior() throws Exception {
		useCase.guardarFirma(P12Pruebas.vigente(tmp, "Primera", "clave1"), "clave1", "admin");
		useCase.guardarFirma(P12Pruebas.vigente(tmp, "Segunda", "clave2"), "clave2", "otro");
		var e = useCase.estadoFirma();
		assertThat(e.titular()).isEqualTo("Segunda");
		assertThat(e.subidaPor()).isEqualTo("otro");
	}

	@Test
	void eliminarLaFirmaLaQuita() throws Exception {
		useCase.guardarFirma(P12Pruebas.vigente(tmp, "Juan Perez", "clave123"), "clave123", "admin");
		useCase.eliminarFirma();
		assertThat(useCase.estadoFirma().configurada()).isFalse();
	}

	@Test
	void sinFirmaCargadaPeroConVariablesDeEntornoElEstadoLoIndica() {
		sri.firma = true;
		var e = useCase.estadoFirma();
		assertThat(e.configurada()).isTrue();
		assertThat(e.origen()).isEqualTo("ENTORNO");
		assertThat(e.titular()).isNull();
	}

	// ───────────── Correo ─────────────

	@Test
	void guardaElCorreoConLaClaveCifrada() {
		var e = useCase.guardarCorreo(new DatosCorreo(" smtp.gmail.com ", 587, "facturas@lachoza.ec", "secreta", "facturas@lachoza.ec"), "admin");

		assertThat(e.origen()).isEqualTo("BASE_DE_DATOS");
		assertThat(e.host()).isEqualTo("smtp.gmail.com");
		assertThat(e.claveGuardada()).isTrue();
		assertThat(configuraciones.guardada.claveCifrada()).doesNotContain("secreta");
		assertThat(cifrador.descifrar(configuraciones.guardada.claveCifrada())).isEqualTo("secreta");
	}

	@Test
	void unaClaveVaciaConservaLaGuardada() {
		useCase.guardarCorreo(new DatosCorreo("smtp.x.com", 587, "u@x.com", "secreta", "u@x.com"), "admin");
		String antes = configuraciones.guardada.claveCifrada();

		useCase.guardarCorreo(new DatosCorreo("smtp.otro.com", 465, "u@x.com", "", "u@x.com"), "admin");

		assertThat(configuraciones.guardada.host()).isEqualTo("smtp.otro.com");
		assertThat(configuraciones.guardada.claveCifrada()).isEqualTo(antes);
	}

	@Test
	void conUsuarioHaceFaltaLaClave() {
		assertThatThrownBy(() -> useCase.guardarCorreo(new DatosCorreo("smtp.x.com", 587, "u@x.com", "", "u@x.com"), "a"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("clave");
		// sin usuario (servidor interno sin autenticacion) no se pide clave
		var e = useCase.guardarCorreo(new DatosCorreo("relay.interno", 25, "", "", "facturas@lachoza.ec"), "a");
		assertThat(e.claveGuardada()).isFalse();
		assertThat(e.usuario()).isNull();
	}

	@Test
	void validaServidorPuertoYRemitente() {
		assertThatThrownBy(() -> useCase.guardarCorreo(new DatosCorreo(" ", 587, "", "", "a@b.com"), "a"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("servidor");
		assertThatThrownBy(() -> useCase.guardarCorreo(new DatosCorreo("h", 0, "", "", "a@b.com"), "a"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("puerto");
		assertThatThrownBy(() -> useCase.guardarCorreo(new DatosCorreo("h", 70000, "", "", "a@b.com"), "a"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("puerto");
		assertThatThrownBy(() -> useCase.guardarCorreo(new DatosCorreo("h", 587, "", "", "no-es-correo"), "a"))
				.isInstanceOf(BusinessException.class).hasMessageContaining("remitente");
		assertThat(configuraciones.guardada).isNull();
	}

	@Test
	void eliminarElCorreoVuelveAlEstadoAnterior() {
		useCase.guardarCorreo(new DatosCorreo("smtp.x.com", 587, "u@x.com", "s", "u@x.com"), "a");
		useCase.eliminarCorreo();
		assertThat(configuraciones.guardada).isNull();
		assertThat(useCase.estadoCorreo().origen()).isEqualTo("NINGUNA");
	}

	@Test
	void elCorreoDePruebaSeEnviaConElNombreDelNegocio() {
		correo.configurado = true;
		useCase.probarCorreo(" prueba@correo.com ");
		assertThat(correo.enviados).hasSize(1);
		assertThat(correo.enviados.get(0)[0]).isEqualTo("La Choza");
		assertThat(correo.enviados.get(0)[1]).isEqualTo("prueba@correo.com");
		assertThat(correo.enviados.get(0)[2]).contains("Prueba de correo");
	}

	@Test
	void elCorreoDePruebaValidaDestinoConfiguracionYFallos() {
		assertThatThrownBy(() -> useCase.probarCorreo("no-es-correo")).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> useCase.probarCorreo("a@b.com")).isInstanceOf(BusinessException.class)
				.hasMessageContaining("configura el servidor");
		correo.configurado = true;
		correo.falla = true;
		assertThatThrownBy(() -> useCase.probarCorreo("a@b.com")).isInstanceOf(BusinessException.class)
				.hasMessageContaining("buzón no existe");
	}
}
