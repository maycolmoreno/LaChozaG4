package com.lachozag4.pisip.dominio.servicios;

/** Cifra y descifra secretos (claves) antes de guardarlos en la base de datos. */
public interface ICifrador {

	String cifrar(String textoClaro);

	/** Si no se puede descifrar (llave maestra distinta, dato alterado) lanza IllegalStateException. */
	String descifrar(String textoCifrado);
}
