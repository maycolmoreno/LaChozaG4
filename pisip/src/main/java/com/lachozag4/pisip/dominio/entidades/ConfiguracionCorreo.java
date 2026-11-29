package com.lachozag4.pisip.dominio.entidades;

import java.time.LocalDateTime;

/** Servidor de correo (SMTP) configurado en el sistema. La clave va cifrada; nunca se muestra. */
public record ConfiguracionCorreo(
		String host,
		int puerto,
		String usuario,
		String claveCifrada,
		String remitente,
		String actualizadoPor,
		LocalDateTime fecha) {
}
