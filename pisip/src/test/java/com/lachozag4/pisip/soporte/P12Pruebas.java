package com.lachozag4.pisip.soporte;

import java.nio.file.Files;
import java.nio.file.Path;

/** Crea firmas electronicas (.p12) de prueba con keytool, sin necesitar una firma real. */
public final class P12Pruebas {

	private P12Pruebas() {
	}

	/** Firma vigente por 30 dias, a nombre de "cn". */
	public static byte[] vigente(Path carpeta, String cn, String clave) throws Exception {
		return crear(carpeta, cn, clave, null, 30);
	}

	/** Firma que ya vencio (empezo hace mucho y duro un dia). */
	public static byte[] vencida(Path carpeta, String cn, String clave) throws Exception {
		return crear(carpeta, cn, clave, "2020/01/01 00:00:00", 1);
	}

	private static byte[] crear(Path carpeta, String cn, String clave, String inicio, int dias) throws Exception {
		Path archivo = carpeta.resolve("firma-" + System.nanoTime() + ".p12");
		String keytool = Path.of(System.getProperty("java.home"), "bin", "keytool").toString();
		var comando = new java.util.ArrayList<>(java.util.List.of(keytool, "-genkeypair", "-alias", "prueba", "-keyalg", "RSA",
				"-keysize", "2048", "-validity", String.valueOf(dias), "-storetype", "PKCS12", "-keystore", archivo.toString(),
				"-storepass", clave, "-dname", "CN=" + cn + ", O=Choza, C=EC"));
		if (inicio != null) {
			comando.add("-startdate");
			comando.add(inicio);
		}
		Process p = new ProcessBuilder(comando).redirectErrorStream(true).start();
		String salida = new String(p.getInputStream().readAllBytes());
		if (p.waitFor() != 0) throw new IllegalStateException("keytool fallo: " + salida);
		return Files.readAllBytes(archivo);
	}
}
