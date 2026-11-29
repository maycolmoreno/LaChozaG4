package com.lachozag4.pisip.infraestructura.correo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.lachozag4.pisip.aplicacion.excepciones.CorreoException;
import com.lachozag4.pisip.dominio.entidades.ConfiguracionCorreo;
import com.lachozag4.pisip.dominio.repositorios.IConfiguracionCorreoRepositorio;
import com.lachozag4.pisip.infraestructura.seguridad.CifradorAesGcm;

/** El correo se envia con el servidor guardado en el sistema (clave cifrada) y cambia sin reiniciar. */
class CorreoConfigurableTest {

	static class ConfigEnMemoria implements IConfiguracionCorreoRepositorio {
		ConfiguracionCorreo guardada;

		@Override public Optional<ConfiguracionCorreo> obtener() { return Optional.ofNullable(guardada); }
		@Override public void guardar(ConfiguracionCorreo c) { guardada = c; }
		@Override public void eliminar() { guardada = null; }
	}

	@RegisterExtension
	static GreenMailExtension servidor = new GreenMailExtension(ServerSetupTest.SMTP)
			.withConfiguration(GreenMailConfiguration.aConfig().withUser("facturas@lachoza.ec", "clave123"));

	@TempDir
	Path tmp;

	private ConfiguracionCorreo config(CifradorAesGcm cifrador, String clave) {
		return new ConfiguracionCorreo("localhost", ServerSetupTest.SMTP.getPort(), "facturas@lachoza.ec",
				cifrador.cifrar(clave), "facturas@lachoza.ec", "admin", LocalDateTime.now());
	}

	@Test
	void enviaConElServidorGuardadoEnElSistemaDescifrandoLaClave() throws Exception {
		var repo = new ConfigEnMemoria();
		var cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		var correo = new CorreoConfigurable(repo, cifrador, CorreoSmtp.desde("", 587, "", "", ""));
		assertThat(correo.configurado()).isFalse();

		repo.guardar(config(cifrador, "clave123"));
		assertThat(correo.configurado()).isTrue();
		correo.enviar("La Choza", "cliente@correo.com", "Prueba", "Hola", List.of());

		assertThat(servidor.getReceivedMessages()).hasSize(1);
		assertThat(servidor.getReceivedMessages()[0].getSubject()).isEqualTo("Prueba");
	}

	@Test
	void unaClaveGuardadaIncorrectaFallaSinEnviarNada() {
		var repo = new ConfigEnMemoria();
		var cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		repo.guardar(config(cifrador, "clave-mala"));
		var correo = new CorreoConfigurable(repo, cifrador, CorreoSmtp.desde("", 587, "", "", ""));

		assertThatThrownBy(() -> correo.enviar(null, "a@b.com", "x", "y", List.of())).isInstanceOf(CorreoException.class);
		assertThat(servidor.getReceivedMessages()).isEmpty();
	}

	@Test
	void sinConfiguracionGuardadaUsaLasVariablesDeEntornoYLaGuardadaTienePrioridad() throws Exception {
		var repo = new ConfigEnMemoria();
		var cifrador = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		var entorno = CorreoSmtp.desde("localhost", ServerSetupTest.SMTP.getPort(), "facturas@lachoza.ec", "clave123", null);
		var correo = new CorreoConfigurable(repo, cifrador, entorno);

		assertThat(correo.configurado()).isTrue(); // por el entorno
		correo.enviar(null, "a@b.com", "Con entorno", "x", List.of());
		assertThat(servidor.getReceivedMessages()).hasSize(1);

		repo.guardar(new ConfiguracionCorreo("servidor-inexistente.invalid", 587, null, null, "otro@lachoza.ec", "admin",
				LocalDateTime.now()));
		assertThatThrownBy(() -> correo.enviar(null, "a@b.com", "x", "y", List.of())).isInstanceOf(CorreoException.class);

		repo.eliminar();
		correo.enviar(null, "a@b.com", "Otra vez con entorno", "x", List.of());
		assertThat(servidor.getReceivedMessages()).hasSize(2);
	}

	@Test
	void siSePierdeLaLlaveMaestraElCorreoQuedaSinConfigurarYExplicaQueHacer() {
		var repo = new ConfigEnMemoria();
		repo.guardar(config(new CifradorAesGcm(tmp.resolve("vieja.key"), ""), "clave123"));
		var correo = new CorreoConfigurable(repo, new CifradorAesGcm(tmp.resolve("nueva.key"), ""), CorreoSmtp.desde("", 587, "", "", ""));

		assertThat(correo.configurado()).isFalse();
		assertThatThrownBy(() -> correo.enviar(null, "a@b.com", "x", "y", List.of())).isInstanceOf(CorreoException.class)
				.hasMessageContaining("vuelve a configurarla");
	}
}
