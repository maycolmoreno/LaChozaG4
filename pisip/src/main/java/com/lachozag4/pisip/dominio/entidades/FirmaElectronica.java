package com.lachozag4.pisip.dominio.entidades;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Firma electronica (.p12) cargada en el sistema. La clave va cifrada; nunca se muestra. */
public record FirmaElectronica(
		byte[] archivo,
		String claveCifrada,
		String titular,
		LocalDate validoDesde,
		LocalDate validoHasta,
		String subidaPor,
		LocalDateTime fecha) {
}
