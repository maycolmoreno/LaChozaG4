package com.lachozag4.pisip.dominio.servicios;

import com.lachozag4.pisip.dominio.entidades.Factura;

/** Genera la factura imprimible (RIDE) en PDF a partir del XML firmado. */
public interface IGeneradorRide {

	byte[] generarPdf(Factura factura);
}
