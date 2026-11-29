package com.lachozag4.pisip.infraestructura.seguridad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.lachozag4.pisip.dominio.servicios.ICifrador;

/**
 * Cifra secretos con AES-256-GCM. La llave maestra NO esta en la base de datos: vive en un archivo del servidor
 * (se crea sola la primera vez) o se entrega por la variable APP_CLAVE_MAESTRA_VALOR (32 bytes en Base64).
 * Asi una copia de la base de datos por si sola no permite leer las claves guardadas.
 */
public class CifradorAesGcm implements ICifrador {

	private static final int LONGITUD_IV = 12;
	private static final int LONGITUD_ETIQUETA_BITS = 128;
	private static final SecureRandom ALEATORIO = new SecureRandom();

	private final Path rutaLlave;
	private final String llaveBase64;
	private volatile SecretKeySpec llave;

	/**
	 * @param rutaLlave archivo donde vive (o se creara) la llave maestra
	 * @param llaveBase64 llave maestra entregada directamente (tiene prioridad sobre el archivo); vacia si no se usa
	 */
	public CifradorAesGcm(Path rutaLlave, String llaveBase64) {
		this.rutaLlave = rutaLlave;
		this.llaveBase64 = llaveBase64 == null ? "" : llaveBase64.trim();
	}

	@Override
	public String cifrar(String textoClaro) {
		try {
			byte[] iv = new byte[LONGITUD_IV];
			ALEATORIO.nextBytes(iv);
			Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
			c.init(Cipher.ENCRYPT_MODE, llave(), new GCMParameterSpec(LONGITUD_ETIQUETA_BITS, iv));
			byte[] cifrado = c.doFinal(textoClaro.getBytes(StandardCharsets.UTF_8));
			byte[] todo = new byte[iv.length + cifrado.length];
			System.arraycopy(iv, 0, todo, 0, iv.length);
			System.arraycopy(cifrado, 0, todo, iv.length, cifrado.length);
			return Base64.getEncoder().encodeToString(todo);
		} catch (IllegalStateException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo cifrar el dato: " + e.getMessage(), e);
		}
	}

	@Override
	public String descifrar(String textoCifrado) {
		try {
			byte[] todo = Base64.getDecoder().decode(textoCifrado);
			if (todo.length <= LONGITUD_IV) throw new IllegalArgumentException("dato demasiado corto");
			Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
			c.init(Cipher.DECRYPT_MODE, llave(),
					new GCMParameterSpec(LONGITUD_ETIQUETA_BITS, Arrays.copyOfRange(todo, 0, LONGITUD_IV)));
			return new String(c.doFinal(Arrays.copyOfRange(todo, LONGITUD_IV, todo.length)), StandardCharsets.UTF_8);
		} catch (IllegalStateException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo descifrar el dato guardado: la llave maestra del servidor cambió "
					+ "o el dato está dañado. Vuelve a cargarlo en Configuración.", e);
		}
	}

	private SecretKeySpec llave() {
		SecretKeySpec l = llave;
		if (l == null) {
			synchronized (this) {
				if (llave == null) llave = cargarLlave();
				l = llave;
			}
		}
		return l;
	}

	private SecretKeySpec cargarLlave() {
		try {
			if (!llaveBase64.isEmpty()) return desdeBase64(llaveBase64);
			if (Files.isRegularFile(rutaLlave))
				return desdeBase64(Files.readString(rutaLlave, StandardCharsets.UTF_8).trim());

			byte[] nueva = new byte[32];
			ALEATORIO.nextBytes(nueva);
			Files.createDirectories(rutaLlave.toAbsolutePath().getParent());
			Files.writeString(rutaLlave, Base64.getEncoder().encodeToString(nueva), StandardCharsets.UTF_8);
			restringirAcceso(rutaLlave);
			return new SecretKeySpec(nueva, "AES");
		} catch (IOException e) {
			throw new IllegalStateException("No se pudo leer ni crear la llave maestra en " + rutaLlave + ": " + e.getMessage(), e);
		}
	}

	private static SecretKeySpec desdeBase64(String base64) {
		byte[] bytes = Base64.getDecoder().decode(base64);
		if (bytes.length != 32)
			throw new IllegalStateException("La llave maestra debe tener 32 bytes (AES-256)");
		return new SecretKeySpec(bytes, "AES");
	}

	/** Deja el archivo legible solo por el usuario que corre el servidor (mejor esfuerzo segun el sistema). */
	private static void restringirAcceso(Path archivo) {
		try {
			Files.setPosixFilePermissions(archivo, PosixFilePermissions.fromString("rw-------"));
			return;
		} catch (UnsupportedOperationException | IOException e) {
			// no es un sistema POSIX (Windows): se intenta con ACL
		}
		AclFileAttributeView acl = Files.getFileAttributeView(archivo, AclFileAttributeView.class);
		if (acl == null) return;
		List<AclEntry> original = null;
		try {
			original = acl.getAcl();
			var dueno = Files.getOwner(archivo);
			// todos los permisos para el dueno (incluye SYNCHRONIZE, que Windows exige para abrir el archivo)
			AclEntry soloDueno = AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(dueno)
					.setPermissions(java.util.EnumSet.allOf(AclEntryPermission.class)).build();
			acl.setAcl(List.of(soloDueno));
			Files.readAllBytes(archivo); // si el propio servidor ya no puede leerlo, se deshace
		} catch (Exception e) {
			try {
				if (original != null) acl.setAcl(original);
			} catch (Exception ignorada) {
				// se deja como estaba
			}
		}
	}
}
