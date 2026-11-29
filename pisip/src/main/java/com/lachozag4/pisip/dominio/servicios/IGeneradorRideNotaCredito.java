package com.lachozag4.pisip.dominio.servicios;

import com.lachozag4.pisip.dominio.entidades.NotaCredito;

/** Genera la nota de credito imprimible (RIDE) en PDF a partir del XML firmado. */
public interface IGeneradorRideNotaCredito {

	byte[] generarPdf(NotaCredito nota);
}
