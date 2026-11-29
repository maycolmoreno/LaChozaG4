package com.lachozag4.pisip.presentacion.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Servidor de correo (SMTP). La clave vacia conserva la ya guardada. */
@Data
public class CorreoConfigRequestDTO {

	@NotBlank(message = "El servidor es obligatorio")
	@Size(max = 200, message = "El servidor no puede pasar de 200 caracteres")
	private String host;

	private int puerto = 587;

	@Size(max = 200, message = "El usuario no puede pasar de 200 caracteres")
	private String usuario;

	@Size(max = 200, message = "La clave no puede pasar de 200 caracteres")
	private String clave;

	@NotBlank(message = "El remitente es obligatorio")
	@Size(max = 200, message = "El remitente no puede pasar de 200 caracteres")
	private String remitente;
}
