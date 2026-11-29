package com.lachozag4.pisip.infraestructura.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CifradorAesGcmTest {

	@TempDir
	Path tmp;

	@Test
	void cifraYDescifraSinPerderNada() {
		var c = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		String clave = "Mi clave: ñandú ✓ con tildes áéíóú";
		String cifrado = c.cifrar(clave);

		assertThat(cifrado).doesNotContain("clave").doesNotContain("ñandú");
		assertThat(c.descifrar(cifrado)).isEqualTo(clave);
	}

	@Test
	void elMismoTextoDaCifradosDistintosCadaVez() {
		var c = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		assertThat(c.cifrar("igual")).isNotEqualTo(c.cifrar("igual"));
	}

	@Test
	void creaLaLlaveMaestraUnaVezYLaReutiliza() throws Exception {
		Path archivo = tmp.resolve("sub/carpeta/llave.key");
		String cifrado = new CifradorAesGcm(archivo, "").cifrar("secreto");

		assertThat(archivo).exists();
		assertThat(Base64.getDecoder().decode(Files.readString(archivo).trim())).hasSize(32);
		// otra instancia (por ejemplo tras reiniciar el servidor) lee la misma llave y descifra
		assertThat(new CifradorAesGcm(archivo, "").descifrar(cifrado)).isEqualTo("secreto");
	}

	@Test
	void sinLaLlaveMaestraNoSePuedeDescifrar() {
		String cifrado = new CifradorAesGcm(tmp.resolve("a.key"), "").cifrar("secreto");
		assertThatThrownBy(() -> new CifradorAesGcm(tmp.resolve("b.key"), "").descifrar(cifrado))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("llave maestra");
	}

	@Test
	void unDatoAlteradoSeDetectaYNoSeDevuelveBasura() {
		var c = new CifradorAesGcm(tmp.resolve("llave.key"), "");
		byte[] bytes = Base64.getDecoder().decode(c.cifrar("secreto"));
		bytes[bytes.length - 1] ^= 1;
		String alterado = Base64.getEncoder().encodeToString(bytes);
		assertThatThrownBy(() -> c.descifrar(alterado)).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> c.descifrar("no-es-base64-%%%")).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> c.descifrar("AAAA")).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void laLlaveSePuedeEntregarPorVariableYTienePrioridad() {
		String llave = Base64.getEncoder().encodeToString(new byte[32]);
		var c = new CifradorAesGcm(tmp.resolve("no-se-crea.key"), llave);
		assertThat(c.descifrar(c.cifrar("x"))).isEqualTo("x");
		assertThat(tmp.resolve("no-se-crea.key")).doesNotExist();

		var corta = new CifradorAesGcm(tmp.resolve("x.key"), Base64.getEncoder().encodeToString(new byte[10]));
		assertThatThrownBy(() -> corta.cifrar("x")).isInstanceOf(IllegalStateException.class).hasMessageContaining("32 bytes");
	}
}
