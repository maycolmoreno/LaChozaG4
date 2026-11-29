package com.lachozag4.pisip.infraestructura.sri;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.lachozag4.pisip.dominio.entidades.FirmaElectronica;
import com.lachozag4.pisip.dominio.repositorios.IFirmaRepositorio;
import com.lachozag4.pisip.dominio.servicios.ClaveAcceso;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo;
import com.lachozag4.pisip.dominio.servicios.FacturaCalculo.LineaVenta;
import com.lachozag4.pisip.infraestructura.seguridad.CifradorAesGcm;
import com.lachozag4.pisip.soporte.P12Pruebas;

/** El servicio del SRI firma con la firma cargada en el sistema, y usa las variables de entorno solo como respaldo. */
class ServicioSriFirmaGuardadaTest {

	static class FirmaEnMemoria implements IFirmaRepositorio {
		FirmaElectronica guardada;

		@Override public Optional<FirmaElectronica> obtener() { return Optional.ofNullable(guardada); }
		@Override public void guardar(FirmaElectronica f) { guardada = f; }
		@Override public void eliminar() { guardada = null; }
	}

	@TempDir
	Path tmp;

	private static String xml() {
		var calculo = FacturaCalculo.calcular(List.of(new LineaVenta("P1", "Cono", 1, 1.15, 15)));
		return FacturaXmlBuilder.construir(
				new FacturaXmlBuilder.Emisor("1105750077001", "La Choza", "La Choza", "Calle 1", "001", "001", true),
				new FacturaXmlBuilder.Comprador("07", "9999999999999", "CONSUMIDOR FINAL", null, null, null),
				ClaveAcceso.generar(LocalDate.of(2026, 11, 29), "1105750077001", 1, "001", "001", 1, "12345678"), 1, 1,
				LocalDate.of(2026, 11, 29), calculo, List.of(new FacturaXmlBuilder.PagoFactura("01", calculo.importeTotal())));
	}

	private static String certificadoEn(String xmlFirmado) throws Exception {
		var doc = DocumentBuilderFactory.newInstance();
		doc.setNamespaceAware(true);
		var d = doc.newDocumentBuilder().parse(new ByteArrayInputStream(xmlFirmado.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		return d.getElementsByTagNameNS(XadesBesFirmador.DS, "X509Certificate").item(0).getTextContent().replaceAll("\\s+", "");
	}

	private static String certificadoDe(byte[] p12, String clave) throws Exception {
		KeyStore ks = KeyStore.getInstance("PKCS12");
		ks.load(new ByteArrayInputStream(p12), clave.toCharArray());
		return Base64.getEncoder().encodeToString(((X509Certificate) ks.getCertificate("prueba")).getEncoded());
	}

	private void cargar(FirmaEnMemoria repo, CifradorAesGcm cifrador, byte[] p12, String clave) {
		repo.guardar(new FirmaElectronica(p12, cifrador.cifrar(clave), "Prueba", LocalDate.now().minusDays(1),
				LocalDate.now().plusDays(29), "admin", LocalDateTime.now()));
	}

	@Test
	void firmaConLaFirmaCargadaEnElSistemaSinVariablesDeEntorno() throws Exception {
		var repo = new FirmaEnMemoria();
		var cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		var servicio = new ServicioSriImpl(repo, cifrador, "", "", Duration.ofSeconds(5));
		assertThat(servicio.firmaConfigurada()).isFalse();

		byte[] p12 = P12Pruebas.vigente(tmp, "Juan Perez", "clave123");
		cargar(repo, cifrador, p12, "clave123");

		assertThat(servicio.firmaConfigurada()).isTrue();
		String firmado = servicio.firmar(xml());
		assertThat(firmado).contains("<ds:Signature");
		assertThat(certificadoEn(firmado)).isEqualTo(certificadoDe(p12, "clave123"));
	}

	@Test
	void alCambiarLaFirmaSeUsaLaNuevaSinReiniciar() throws Exception {
		var repo = new FirmaEnMemoria();
		var cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		var servicio = new ServicioSriImpl(repo, cifrador, "", "", Duration.ofSeconds(5));

		byte[] primera = P12Pruebas.vigente(tmp, "Primera", "clave1");
		cargar(repo, cifrador, primera, "clave1");
		String conPrimera = certificadoEn(servicio.firmar(xml()));

		byte[] segunda = P12Pruebas.vigente(tmp, "Segunda", "clave2");
		cargar(repo, cifrador, segunda, "clave2");
		String conSegunda = certificadoEn(servicio.firmar(xml()));

		assertThat(conPrimera).isEqualTo(certificadoDe(primera, "clave1"));
		assertThat(conSegunda).isEqualTo(certificadoDe(segunda, "clave2")).isNotEqualTo(conPrimera);
	}

	@Test
	void sinFirmaCargadaSeUsanLasVariablesDeEntornoComoRespaldo() throws Exception {
		byte[] p12 = P12Pruebas.vigente(tmp, "De entorno", "claveEnv");
		Path archivo = tmp.resolve("entorno.p12");
		Files.write(archivo, p12);
		var servicio = new ServicioSriImpl(new FirmaEnMemoria(), new CifradorAesGcm(tmp.resolve("llave.key"), ""),
				archivo.toString(), "claveEnv", Duration.ofSeconds(5));

		assertThat(servicio.firmaConfigurada()).isTrue();
		assertThat(certificadoEn(servicio.firmar(xml()))).isEqualTo(certificadoDe(p12, "claveEnv"));
	}

	@Test
	void laFirmaCargadaEnElSistemaTienePrioridadSobreLaDeEntorno() throws Exception {
		byte[] deEntorno = P12Pruebas.vigente(tmp, "De entorno", "claveEnv");
		Path archivo = tmp.resolve("entorno.p12");
		Files.write(archivo, deEntorno);
		var repo = new FirmaEnMemoria();
		var cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		byte[] guardada = P12Pruebas.vigente(tmp, "Guardada", "claveBd");
		cargar(repo, cifrador, guardada, "claveBd");
		var servicio = new ServicioSriImpl(repo, cifrador, archivo.toString(), "claveEnv", Duration.ofSeconds(5));

		assertThat(certificadoEn(servicio.firmar(xml()))).isEqualTo(certificadoDe(guardada, "claveBd"));
	}

	@Test
	void sinNingunaFirmaDaUnErrorClaro() {
		var servicio = new ServicioSriImpl(new FirmaEnMemoria(), new CifradorAesGcm(tmp.resolve("llave.key"), ""), "", "",
				Duration.ofSeconds(5));
		assertThatThrownBy(() -> servicio.firmar(xml())).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("No hay una firma electrónica configurada");
	}

	@Test
	void siSePierdeLaLlaveMaestraElErrorDiceQueHayQueVolverACargarLaFirma() throws Exception {
		var repo = new FirmaEnMemoria();
		cargar(repo, new CifradorAesGcm(tmp.resolve("vieja.key"), ""), P12Pruebas.vigente(tmp, "Juan", "claveX1"), "claveX1");
		var servicio = new ServicioSriImpl(repo, new CifradorAesGcm(tmp.resolve("nueva.key"), ""), "", "", Duration.ofSeconds(5));

		assertThatThrownBy(() -> servicio.firmar(xml())).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("Vuelve a cargarlo en Configuración");
	}
}
